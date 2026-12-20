package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.events.AskPeachEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.WardEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.HeavenlyDoubleHalberdCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.SomethingForNothing;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.skill.PassiveSkillTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 標準版：只有在自己的出牌階段才能「主動使用」牌。棄牌階段 behavior stack 是空的、回合玩家仍是 activePlayer，
 * 原本可以繼續出殺 / 錦囊 / 桃 / 裝備來縮手牌。回應（閃、殺、桃、無懈）不受階段限制。
 */
public class PlayCardOnlyInActionPhaseTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    /** a 有 6 張手牌（含 extra），3 HP → finishAction 後停在棄牌階段需棄 3 張。 */
    private Game gameInDiscardPhase(HandCard... extra) {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        a.damage(1);
        a.getHand().addCardToHand(List.of(extra));
        while (a.getHandSize() < 6) {
            a.getHand().addCardToHand(new Dismantle(SS3003));
        }
        game.finishAction("player-a");
        assertEquals(RoundPhase.Discard, game.getCurrentRound().getRoundPhase());
        assertTrue(game.isTopBehaviorEmpty());
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());
        return game;
    }

    private void assertRejectedWithoutStateChange(Game game, Runnable action) {
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        List<String> handBefore = a.getHand().getCards().stream().map(HandCard::getId).toList();
        int aHp = a.getHP();
        int bHp = b.getHP();
        int graveyardBefore = game.getGraveyard().getGraveYardCards().size();

        assertThrows(IllegalStateException.class, action::run);

        assertEquals(handBefore, a.getHand().getCards().stream().map(HandCard::getId).toList());
        assertEquals(aHp, a.getHP());
        assertEquals(bHp, b.getHP());
        assertEquals(graveyardBefore, game.getGraveyard().getGraveYardCards().size());
        assertFalse(a.getEquipment().hasAnyEquipment());
        assertTrue(game.isTopBehaviorEmpty());
        assertEquals(RoundPhase.Discard, game.getCurrentRound().getRoundPhase());
    }

    @DisplayName("棄牌階段主動出殺 → 拒絕，手牌 / HP / 棄牌堆不變")
    @Test
    public void killInDiscardPhaseRejected() {
        Game game = gameInDiscardPhase(new Kill(BS8008));
        assertRejectedWithoutStateChange(game, () ->
                game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType()));
    }

    @DisplayName("棄牌階段主動吃桃 → 拒絕")
    @Test
    public void peachInDiscardPhaseRejected() {
        Game game = gameInDiscardPhase(new Peach(BH3029));
        assertRejectedWithoutStateChange(game, () ->
                game.playerPlayCard("player-a", BH3029.getCardId(), "player-a", PlayType.ACTIVE.getPlayType()));
    }

    @DisplayName("棄牌階段主動使用錦囊（無中生有）→ 拒絕")
    @Test
    public void scrollInDiscardPhaseRejected() {
        Game game = gameInDiscardPhase(new SomethingForNothing(SH7046));
        assertRejectedWithoutStateChange(game, () ->
                game.playerPlayCard("player-a", SH7046.getCardId(), "player-a", PlayType.ACTIVE.getPlayType()));
    }

    @DisplayName("棄牌階段裝備（赤兔）→ 拒絕")
    @Test
    public void equipmentInDiscardPhaseRejected() {
        Game game = gameInDiscardPhase(new RedRabbitHorse(EH5044));
        assertRejectedWithoutStateChange(game, () ->
                game.playerPlayCard("player-a", EH5044.getCardId(), "", PlayType.ACTIVE.getPlayType()));
    }

    @DisplayName("判定階段（stack 空）主動出殺 → 拒絕")
    @Test
    public void killInJudgementPhaseRejected() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        game.getCurrentRound().setRoundPhase(RoundPhase.Judgement);
        game.getPlayer("player-a").getHand().addCardToHand(new Kill(BS8008));

        assertThrows(IllegalStateException.class, () ->
                game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType()));
        assertEquals(1, game.getPlayer("player-a").getHandSize());
        assertEquals(4, game.getPlayer("player-b").getHP());
    }

    @DisplayName("棄牌階段丈八蛇矛主動出殺 → 拒絕")
    @Test
    public void viperSpearActiveKillInDiscardPhaseRejected() {
        Game game = gameInDiscardPhase(new Kill(BS8008), new Peach(BH3029));
        Player a = game.getPlayer("player-a");
        a.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        List<String> discards = List.of(BS8008.getCardId(), BH3029.getCardId());
        int handBefore = a.getHandSize();

        assertThrows(IllegalStateException.class, () ->
                game.playerUseViperSpearKill("player-a", "player-b", discards));
        assertEquals(handBefore, a.getHandSize());
        assertEquals(4, game.getPlayer("player-b").getHP());
        assertTrue(game.isTopBehaviorEmpty());
    }

    @DisplayName("非出牌階段（判定階段、殺為最後一張手牌）方天畫戟出殺 → 拒絕")
    @Test
    public void halberdKillOutsideActionPhaseRejected() {
        // 方天畫戟需殺為最後一張手牌，棄牌階段手牌必 > HP 不可能成立 → 用 stack 空的判定階段驗證
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        game.getCurrentRound().setRoundPhase(RoundPhase.Judgement);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Kill(BS8008));
        a.getEquipment().setWeapon(new HeavenlyDoubleHalberdCard(EDQ103));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                game.playerUseHeavenlyDoubleHalberdKill("player-a", BS8008.getCardId(), List.of("player-b")));
        assertTrue(ex.getMessage().contains("出牌階段"), ex.getMessage());
        assertEquals(1, a.getHandSize());
        assertEquals(4, game.getPlayer("player-b").getHP());
        assertTrue(game.isTopBehaviorEmpty());
    }

    @DisplayName("出牌階段主動打出閃 → IllegalArgumentException（原本 handler 回 null → NPE）")
    @Test
    public void activeDodgeIsCleanIllegalArgument() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        game.getPlayer("player-a").getHand().addCardToHand(new Dodge(BHK039));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", BHK039.getCardId(), "player-b", PlayType.ACTIVE.getPlayType()));
        assertEquals(1, game.getPlayer("player-a").getHandSize());
    }

    @DisplayName("出牌階段以 playCard 主動打出無懈可擊 → IllegalArgumentException")
    @Test
    public void activeWardViaPlayCardIsCleanIllegalArgument() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        game.getPlayer("player-a").getHand().addCardToHand(new Ward(SSJ011));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SSJ011.getCardId(), "player-b", PlayType.ACTIVE.getPlayType()));
        assertEquals(1, game.getPlayer("player-a").getHandSize());
    }

    @DisplayName("判定階段被閃電劈到瀕死 → 回合玩家自己出桃自救仍可行（回應不受階段限制）")
    @Test
    public void selfPeachWhenDyingInJudgementPhaseStillWorks() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        Deck deck = new Deck();
        deck.add(List.of(new Dismantle(SS3003), new Dismantle(SS3003), new Dismantle(SS3003),
                new Dismantle(SS3003), new Dismantle(SS3003))); // 黑桃 3 → 閃電命中
        game.setDeck(deck);
        Player a = game.getPlayer("player-a");
        a.damage(2); // 2 HP，閃電 3 點 → -1，需兩個桃
        a.addDelayScrollCard(new Lightning(SSA014));
        a.getHand().addCardToHand(List.of(new Peach(BH3029), new Peach(BH4030)));

        List<DomainEvent> events = game.playerTakeTurn(a);
        assertTrue(events.stream().anyMatch(AskPeachEvent.class::isInstance));
        assertEquals(RoundPhase.Judgement, game.getCurrentRound().getRoundPhase());

        game.playerPlayCard("player-a", BH3029.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());
        assertEquals(0, a.getHP());
        game.playerPlayCard("player-a", BH4030.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());

        assertEquals(1, a.getHP());
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRound().getRoundPhase());
    }

    @DisplayName("判定階段（樂不思蜀）他人出無懈可擊 → 仍可行")
    @Test
    public void wardDuringJudgementPhaseStillWorks() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        Deck deck = new Deck();
        deck.add(List.of(new Peach(BH3029), new Peach(BH3029), new Peach(BH3029), new Peach(BH3029), new Peach(BH3029)));
        game.setDeck(deck);
        Player b = game.getPlayer("player-b");
        b.addDelayScrollCard(new Contentment(SC6071));
        game.getPlayer("player-c").getHand().addCardToHand(new Ward(SSJ011));

        game.finishAction("player-a");
        assertEquals(RoundPhase.Judgement, game.getCurrentRound().getRoundPhase());

        List<DomainEvent> events = game.playWardCard("player-c", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());

        assertTrue(events.stream().anyMatch(WardEvent.class::isInstance));
        assertFalse(b.hasAnyDelayScrollCard());
        assertEquals(RoundPhase.Action, game.getCurrentRound().getRoundPhase());
    }
}
