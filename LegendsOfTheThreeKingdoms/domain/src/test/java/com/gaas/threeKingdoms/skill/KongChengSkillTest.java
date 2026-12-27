package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.ShadowHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.behavior.behavior.BorrowedSwordBehavior;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.behavior.behavior.WaitingGreenDragonCrescentBladeResponseBehavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingJiJiangResponseBehavior;
import com.gaas.threeKingdoms.events.AskGreenDragonCrescentBladeEffectEvent;
import com.gaas.threeKingdoms.events.BorrowedSwordEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.WeaponUsurpationEvent;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.GreenDragonCrescentBladeCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

public class KongChengSkillTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    @DisplayName("諸葛亮手牌 0 → 不能被殺指定")
    @Test
    public void killTargetingEmptyHandZhugeLiangThrows() {
        Game game = createGame(General.劉備, General.諸葛亮, General.孫權, General.孫權);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Kill(BS8008));

        assertThrows(IllegalStateException.class, () ->
                game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active"));
    }

    @DisplayName("諸葛亮手牌 0 → 不能被決鬥指定")
    @Test
    public void duelTargetingEmptyHandZhugeLiangThrows() {
        Game game = createGame(General.劉備, General.諸葛亮, General.孫權, General.孫權);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Duel(SSA001));

        assertThrows(IllegalStateException.class, () ->
                game.playerPlayCard("player-a", SSA001.getCardId(), "player-b", "active"));
    }

    @DisplayName("諸葛亮有手牌 → 可被殺指定（空城不生效）")
    @Test
    public void killTargetingZhugeLiangWithHandCardSucceeds() {
        Game game = createGame(General.劉備, General.諸葛亮, General.孫權, General.孫權);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Kill(BS8008));
        b.getHand().addCardToHand(new Peach(BH3029));

        assertDoesNotThrow(() ->
                game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active"));
    }

    @DisplayName("方天畫戟多目標含手牌 0 的諸葛亮 → 拋例外")
    @Test
    public void halberdTargetingEmptyHandZhugeLiangThrows() {
        Game game = createGame(General.劉備, General.諸葛亮, General.孫權, General.孫權);
        Player a = game.getPlayer("player-a");
        a.getEquipment().setWeapon(
                new com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.HeavenlyDoubleHalberdCard(EDQ103));
        a.getHand().addCardToHand(new Kill(BS8008));

        assertThrows(IllegalStateException.class, () ->
                game.playerUseHeavenlyDoubleHalberdKill("player-a", BS8008.getCardId(),
                        java.util.List.of("player-b", "player-c")));
    }

    @DisplayName("丈八蛇矛主動出殺指定手牌 0 的諸葛亮 → 拋例外，兩張手牌沒被棄、未計殺次數")
    @Test
    public void viperSpearActiveKillTargetingEmptyHandZhugeLiangThrows() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        a.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        a.getHand().addCardToHand(java.util.Arrays.asList(new Peach(BH3029), new Dodge(BH2028)));
        int graveyardBefore = game.getGraveyard().size();

        assertThrows(IllegalStateException.class, () ->
                game.playerUseViperSpearKill("player-a", "player-b",
                        List.of(BH3029.getCardId(), BH2028.getCardId())));

        assertEquals(2, a.getHandSize());
        assertEquals(graveyardBefore, game.getGraveyard().size());
        assertFalse(game.getCurrentRound().isShowKill());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("丈八蛇矛主動出殺指定有手牌的諸葛亮 → 可以（空城不生效）")
    @Test
    public void viperSpearActiveKillTargetingZhugeLiangWithHandCardSucceeds() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        a.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        a.getHand().addCardToHand(java.util.Arrays.asList(new Peach(BH3029), new Dodge(BH2028)));
        game.getPlayer("player-b").getHand().addCardToHand(new Kill(BS8008));

        assertDoesNotThrow(() ->
                game.playerUseViperSpearKill("player-a", "player-b",
                        List.of(BH3029.getCardId(), BH2028.getCardId())));
    }

    @DisplayName("借刀殺人：手牌 0 的諸葛亮不在合法殺目標清單內，指定他為殺目標 → 拋例外，借刀殺人仍等待指定")
    @Test
    public void borrowedSwordAttackTargetEmptyHandZhugeLiangThrows() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new BorrowedSword(SCQ064));
        c.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        c.getHand().addCardToHand(new Kill(BS8008));

        game.playerPlayCard("player-a", SCQ064.getCardId(), "player-c", PlayType.ACTIVE.getPlayType());

        List<String> targets = game.getBorrowedSwordAttackTargets(c).stream()
                .map(Player::getId).collect(Collectors.toList());
        assertFalse(targets.contains("player-b"));
        assertTrue(targets.containsAll(List.of("player-a", "player-d")));

        var stageBefore = game.getCurrentRound().getStage();
        assertThrows(IllegalStateException.class, () ->
                game.useBorrowedSwordEffect("player-a", "player-c", "player-b"));

        assertInstanceOf(BorrowedSwordBehavior.class, game.getTopBehavior().peek());
        assertEquals(stageBefore, game.getCurrentRound().getStage());
        assertEquals("player-a", game.getActivePlayer().getId());
        assertEquals(1, c.getHandSize());
        assertNotNull(c.getEquipmentWeaponCard());
    }

    @DisplayName("借刀殺人：B 攻擊範圍內唯一的角色是手牌 0 的諸葛亮 → 不能對 B 出借刀殺人，牌留在手上")
    @Test
    public void borrowedSwordOnlyTargetIsEmptyHandZhugeLiangIsRejected() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new BorrowedSword(SCQ064));
        c.getEquipment().setWeapon(new RepeatingCrossbowCard(ECA066));
        // d 裝 +1 馬 → c 攻擊範圍 1 內只剩 b（a 距離 2）
        game.getPlayer("player-d").getEquipment().setPlusOne(new ShadowHorse(ES5018));

        assertTrue(game.getBorrowedSwordAttackTargets(c).isEmpty());
        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SCQ064.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));

        assertEquals(1, a.getHandSize());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("諸葛亮用最後一張手牌出借刀殺人，B 只殺得到自己 → 打出後就空城、沒有目標可選 → 不能出，牌留在手上")
    @Test
    public void borrowedSwordAsLastCardCannotCountZhugeLiangHimself() {
        Game game = createGame(General.諸葛亮, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new BorrowedSword(SCQ064));
        // d 攻擊範圍 1 內只有 a（c 有 +1 馬）
        game.getPlayer("player-d").getEquipment().setWeapon(new RepeatingCrossbowCard(ECA066));
        game.getPlayer("player-c").getEquipment().setPlusOne(new ShadowHorse(ES5018));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SCQ064.getCardId(), "player-d", PlayType.ACTIVE.getPlayType()));
        assertEquals(1, a.getHandSize());
        assertTrue(game.getTopBehavior().isEmpty());

        // 還有別的手牌就不會空城，可以指定自己
        a.getHand().addCardToHand(new Kill(BS8008));
        game.playerPlayCard("player-a", SCQ064.getCardId(), "player-d", PlayType.ACTIVE.getPlayType());
        game.useBorrowedSwordEffect("player-a", "player-d", "player-a");
        assertTrue(game.getTopBehavior().isEmpty());
    }

    // ===== 青龍偃月刀追殺 =====

    @DisplayName("青龍偃月刀：諸葛亮以最後一張手牌出閃 → 空城，不詢問青龍追殺，殺結束")
    @Test
    public void greenDragonNotAskedWhenZhugeLiangDodgesWithLastCard() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getEquipment().setWeapon(new GreenDragonCrescentBladeCard(ES5005));
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS9009)));
        b.getHand().addCardToHand(new Dodge(BH2028));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.playerPlayCard("player-b", BH2028.getCardId(), "player-a",
                PlayType.ACTIVE.getPlayType());

        assertFalse(events.stream().anyMatch(e -> e instanceof AskGreenDragonCrescentBladeEffectEvent));
        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals("player-a", game.getActivePlayer().getId());
        assertEquals(4, b.getHP());
        assertTrue(a.getHand().getCard(BS9009.getCardId()).isPresent(), "追殺的殺仍在手上");
    }

    @DisplayName("青龍偃月刀：諸葛亮出閃後仍有手牌 → 照常詢問青龍追殺（空城不生效）")
    @Test
    public void greenDragonAskedWhenZhugeLiangStillHasCards() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getEquipment().setWeapon(new GreenDragonCrescentBladeCard(ES5005));
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS9009)));
        b.getHand().addCardToHand(Arrays.asList(new Dodge(BH2028), new Peach(BH3029)));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.playerPlayCard("player-b", BH2028.getCardId(), "player-a",
                PlayType.ACTIVE.getPlayType());

        assertTrue(events.stream().anyMatch(e -> e instanceof AskGreenDragonCrescentBladeEffectEvent));
        assertInstanceOf(WaitingGreenDragonCrescentBladeResponseBehavior.class, game.peekTopBehavior());
    }

    @DisplayName("青龍偃月刀：詢問追殺時目標已手牌 0（防呆）→ 選 KILL 拋例外，殺沒被打出")
    @Test
    public void greenDragonFollowUpKillOnEmptyHandZhugeLiangThrows() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getEquipment().setWeapon(new GreenDragonCrescentBladeCard(ES5005));
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS9009)));
        b.getHand().addCardToHand(Arrays.asList(new Dodge(BH2028), new Peach(BH3029)));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        game.playerPlayCard("player-b", BH2028.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());
        b.getHand().setCards(new ArrayList<>());
        int graveyardBefore = game.getGraveyard().size();

        assertThrows(IllegalStateException.class, () ->
                game.playerUseGreenDragonCrescentBladeEffect("player-a",
                        AskGreenDragonCrescentBladeEffectEvent.Choice.KILL, BS9009.getCardId()));

        assertTrue(a.getHand().getCard(BS9009.getCardId()).isPresent());
        assertEquals(graveyardBefore, game.getGraveyard().size());
        assertInstanceOf(WaitingGreenDragonCrescentBladeResponseBehavior.class, game.peekTopBehavior());
    }

    // ===== 借刀殺人：B 回應時重新檢查 C =====

    @DisplayName("借刀殺人：諸葛亮(C) 在無懈連鎖打出最後一張無懈、借刀仍生效 → 空城，B 不能出殺，武器直接交給 A")
    @Test
    public void borrowedSwordTargetLosesLastCardInWardChainGivesWeapon() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        Player c = game.getPlayer("player-c");
        Player d = game.getPlayer("player-d");
        a.getHand().addCardToHand(new BorrowedSword(SCQ064));
        b.getHand().addCardToHand(new Ward(SSJ011));
        c.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        c.getHand().addCardToHand(new Kill(BS8008));
        d.getHand().addCardToHand(new Ward(SCQ077));

        game.playerPlayCard("player-a", SCQ064.getCardId(), "player-c", PlayType.ACTIVE.getPlayType());
        game.useBorrowedSwordEffect("player-a", "player-c", "player-b");
        game.playWardCard("player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.playWardCard("player-d", SCQ077.getCardId(), PlayType.ACTIVE.getPlayType());

        assertEquals(0, b.getHandSize());
        assertFalse(events.stream().anyMatch(e -> e instanceof BorrowedSwordEvent));
        assertTrue(events.stream().anyMatch(e -> e instanceof WeaponUsurpationEvent));
        assertNull(c.getEquipmentWeaponCard());
        assertTrue(a.getHand().getCard(ESQ025.getCardId()).isPresent());
        assertTrue(c.getHand().getCard(BS8008.getCardId()).isPresent(), "B 的殺沒被打出");
        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals("player-a", game.getActivePlayer().getId());
    }

    /** 借刀殺人已要求 C 出殺（BorrowedSwordEvent）後，把 B 的手牌清空模擬「C 已手牌 0」。 */
    private Game borrowedSwordAskingKillThenTargetEmptied(General borrowed) {
        Game game = createGame(General.甘寧, General.諸葛亮, borrowed, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new BorrowedSword(SCQ064));
        b.getHand().addCardToHand(new Peach(BH3029));
        c.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        c.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH4030), new Dodge(BH2028)));

        game.playerPlayCard("player-a", SCQ064.getCardId(), "player-c", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> effect = game.useBorrowedSwordEffect("player-a", "player-c", "player-b");
        assertTrue(effect.stream().anyMatch(e -> e instanceof BorrowedSwordEvent));
        b.getHand().setCards(new ArrayList<>());
        return game;
    }

    @DisplayName("借刀殺人：B 回應出殺時 C 已手牌 0 的諸葛亮 → 拒絕這張殺（牌不動），B 仍可放棄交武器")
    @Test
    public void borrowedSwordResponseKillOnEmptyHandZhugeLiangThrows() {
        Game game = borrowedSwordAskingKillThenTargetEmptied(General.甘寧);
        Player c = game.getPlayer("player-c");
        int graveyardBefore = game.getGraveyard().size();

        assertThrows(IllegalStateException.class, () ->
                game.playerPlayCard("player-c", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType()));
        assertEquals(3, c.getHandSize());
        assertEquals(graveyardBefore, game.getGraveyard().size());
        assertInstanceOf(BorrowedSwordBehavior.class, game.peekTopBehavior());

        List<DomainEvent> skip = game.playerPlayCard("player-c", "", "player-a", PlayType.SKIP.getPlayType());
        assertTrue(skip.stream().anyMatch(e -> e instanceof WeaponUsurpationEvent));
        assertTrue(game.getPlayer("player-a").getHand().getCard(ESQ025.getCardId()).isPresent());
    }

    @DisplayName("借刀殺人：B 以丈八蛇矛回應、C 已手牌 0 的諸葛亮 → 拋例外，兩張手牌沒被棄")
    @Test
    public void borrowedSwordViperSpearResponseOnEmptyHandZhugeLiangThrows() {
        Game game = borrowedSwordAskingKillThenTargetEmptied(General.甘寧);
        Player c = game.getPlayer("player-c");
        int graveyardBefore = game.getGraveyard().size();

        assertThrows(IllegalStateException.class, () ->
                game.playerUseViperSpearKill("player-c", "player-b",
                        List.of(BH4030.getCardId(), BH2028.getCardId())));
        assertEquals(3, c.getHandSize());
        assertEquals(graveyardBefore, game.getGraveyard().size());
        assertInstanceOf(BorrowedSwordBehavior.class, game.peekTopBehavior());
    }

    @DisplayName("借刀殺人：B(關羽) 以武聖轉化殺回應、C 已手牌 0 的諸葛亮 → 拋例外，來源牌沒被棄")
    @Test
    public void borrowedSwordWuShengResponseOnEmptyHandZhugeLiangThrows() {
        Game game = borrowedSwordAskingKillThenTargetEmptied(General.關羽);
        Player c = game.getPlayer("player-c");
        int graveyardBefore = game.getGraveyard().size();

        assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect("player-c", "武聖", "KILL", List.of(BH4030.getCardId()), "player-b"));
        assertEquals(3, c.getHandSize());
        assertEquals(graveyardBefore, game.getGraveyard().size());
        assertInstanceOf(BorrowedSwordBehavior.class, game.peekTopBehavior());
    }

    // ===== 激將代出借刀殺人的殺 =====

    /** a = 甘寧（回合玩家），b = 劉備主公（裝諸葛連弩、無殺），c = 諸葛亮（蜀、借刀殺人的殺目標），d = 甘寧。 */
    private Game jiJiangBorrowedSwordGame(HandCard... zhugeCards) {
        Game game = new Game();
        game.initDeck();
        Player a = buildPlayer("player-a", General.甘寧, Role.REBEL);
        Player b = buildPlayer("player-b", General.劉備, Role.MONARCH);
        Player c = buildPlayer("player-c", General.諸葛亮, Role.MINISTER);
        Player d = buildPlayer("player-d", General.甘寧, Role.TRAITOR);
        game.setPlayers(Arrays.asList(a, b, c, d));
        game.setCurrentRound(new Round(a));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.enterPhase(new Normal(game));
        a.getHand().addCardToHand(new BorrowedSword(SCK065));
        b.getEquipment().setWeapon(new RepeatingCrossbowCard(ECA066));
        c.getHand().addCardToHand(Arrays.asList(zhugeCards));

        game.playerPlayCard("player-a", SCK065.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        game.useBorrowedSwordEffect("player-a", "player-b", "player-c");
        game.playerUseSkillEffect("player-b", "激將", "ACCEPT", null, null);
        return game;
    }

    @DisplayName("激將代出借刀殺人的殺：諸葛亮交出最後一張殺給劉備殺自己 → 空城，拒絕代出（牌不動），可改拒絕")
    @Test
    public void jiJiangBorrowedSwordZhugeLiangGivingLastKillToKillHimselfIsRejected() {
        Game game = jiJiangBorrowedSwordGame(new Kill(BS8008));
        Player c = game.getPlayer("player-c");

        assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect("player-c", "激將", "ACCEPT", List.of(BS8008.getCardId()), null));
        assertEquals(1, c.getHandSize());
        assertTrue(game.getPlayer("player-b").getHand().getCards().isEmpty());
        assertInstanceOf(WaitingJiJiangResponseBehavior.class, game.peekTopBehavior());

        List<DomainEvent> decline = game.playerUseSkillEffect("player-c", "激將", "DECLINE", null, null);
        assertTrue(decline.stream().anyMatch(e -> e instanceof WeaponUsurpationEvent));
        assertEquals(4, c.getHP());
    }

    @DisplayName("激將代出借刀殺人的殺：諸葛亮交出殺後仍有手牌 → 可以（空城不生效），他被問閃")
    @Test
    public void jiJiangBorrowedSwordZhugeLiangGivingKillWithCardsLeftSucceeds() {
        Game game = jiJiangBorrowedSwordGame(new Kill(BS8008), new Peach(BH3029));

        List<DomainEvent> events = game.playerUseSkillEffect("player-c", "激將", "ACCEPT",
                List.of(BS8008.getCardId()), null);
        assertTrue(events.stream().anyMatch(e -> e instanceof com.gaas.threeKingdoms.events.AskDodgeEvent
                && ((com.gaas.threeKingdoms.events.AskDodgeEvent) e).getPlayerId().equals("player-c")));
        assertEquals(List.of(BH3029.getCardId()), game.getPlayer("player-c").getHand().getAllCardIds());
    }
}
