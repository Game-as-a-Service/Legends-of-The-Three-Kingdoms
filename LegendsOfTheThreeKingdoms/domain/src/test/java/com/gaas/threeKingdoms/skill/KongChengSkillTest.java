package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.ShadowHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.behavior.behavior.BorrowedSwordBehavior;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

public class KongChengSkillTest extends PassiveSkillTestBase {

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
}
