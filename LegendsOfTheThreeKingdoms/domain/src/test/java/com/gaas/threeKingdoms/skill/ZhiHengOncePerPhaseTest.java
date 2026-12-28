package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 制衡（標準版）：出牌階段限一次，棄置任意張牌，然後摸等量的牌。
 * 另驗證出牌階段主動技 / 主動轉化在棄牌階段不能發動。
 */
public class ZhiHengOncePerPhaseTest extends PassiveSkillTestBase {

    private static final String A = "player-a";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private Game givenSunQuanGame() {
        Game game = createGame(General.孫權, General.甘寧, General.甘寧, General.甘寧);
        game.getPlayer(A).getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS8021)));
        // 手上的兩張不能同時留在牌堆，否則換牌時可能又摸到同一張，測試偶爾會失敗
        game.getDeck().getCardDeck().removeIf(card -> List.of(BS8008.getCardId(), BS8021.getCardId()).contains(card.getId()));
        return game;
    }

    @DisplayName("同一個出牌階段第二次制衡 → 拒絕，不棄牌也不摸牌")
    @Test
    public void secondZhiHengInSamePhaseRejected() {
        Game game = givenSunQuanGame();
        Player a = game.getPlayer(A);

        game.playerUseSkillEffect(A, "制衡", "ACCEPT", List.of(BS8008.getCardId()), null);
        assertEquals(2, a.getHandSize());
        assertTrue(game.getCurrentRound().getUsedOncePerTurnSkills().contains("制衡"));

        String remaining = a.getHand().getCards().get(0).getId();
        List<String> handBefore = a.getHand().getCards().stream().map(c -> c.getId()).toList();
        int graveyardBefore = game.getGraveyard().getGraveYardDeck().size();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect(A, "制衡", "ACCEPT", List.of(remaining), null));
        assertTrue(ex.getMessage().contains("制衡"), ex.getMessage());
        assertEquals(handBefore, a.getHand().getCards().stream().map(c -> c.getId()).toList(), "被拒絕時手牌不變");
        assertEquals(graveyardBefore, game.getGraveyard().getGraveYardDeck().size(), "被拒絕時不棄牌");
    }

    @DisplayName("制衡帶了不在手上的牌 → 拒絕，不棄任何牌也不消耗次數")
    @Test
    public void invalidZhiHengDoesNotConsumeUse() {
        Game game = givenSunQuanGame();
        Player a = game.getPlayer(A);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect(A, "制衡", "ACCEPT",
                        List.of(BS8008.getCardId(), BH0036.getCardId()), null));
        assertEquals(2, a.getHandSize(), "不能棄一半");
        assertTrue(a.getHand().getCard(BS8008.getCardId()).isPresent());
        assertFalse(game.getCurrentRound().getUsedOncePerTurnSkills().contains("制衡"));

        game.playerUseSkillEffect(A, "制衡", "ACCEPT", List.of(BS8008.getCardId()), null);
        assertEquals(2, a.getHandSize());
    }

    @DisplayName("制衡後跑完一輪，下個回合的出牌階段可以再制衡")
    @Test
    public void zhiHengAvailableAgainNextTurn() {
        Game game = givenSunQuanGame();
        Player a = game.getPlayer(A);
        game.playerUseSkillEffect(A, "制衡", "ACCEPT", List.of(BS8008.getCardId()), null);

        game.finishAction(A);
        game.finishAction("player-b");
        game.finishAction("player-c");
        game.finishAction("player-d");

        assertEquals(A, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertFalse(game.getCurrentRound().getUsedOncePerTurnSkills().contains("制衡"), "換回合重置");

        int handBefore = a.getHandSize();
        String cardId = a.getHand().getCards().get(0).getId();
        game.playerUseSkillEffect(A, "制衡", "ACCEPT", List.of(cardId), null);
        assertEquals(handBefore, a.getHandSize());
        assertFalse(a.getHand().getCard(cardId).isPresent());
    }

    @DisplayName("棄牌階段不能制衡")
    @Test
    public void zhiHengRejectedInDiscardPhase() {
        Game game = createGame(General.孫權, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer(A);
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS8021), new Kill(BH0036),
                new Kill(BH0049), new Kill(BC0062), new Kill(BC0075)));
        game.finishAction(A);
        assertEquals(RoundPhase.Discard, game.getCurrentRoundPhase());

        assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect(A, "制衡", "ACCEPT", List.of(BS8008.getCardId()), null));
        assertEquals(6, a.getHandSize());
    }

    @DisplayName("棄牌階段不能苦肉")
    @Test
    public void kuRouRejectedInDiscardPhase() {
        Game game = createGame(General.黃蓋, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer(A);
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS8021), new Kill(BH0036),
                new Kill(BH0049), new Kill(BC0062), new Kill(BC0075)));
        game.finishAction(A);

        assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect(A, "苦肉", "ACCEPT", null, null));
        assertEquals(4, a.getHP());
        assertEquals(6, a.getHandSize());
    }

    @DisplayName("棄牌階段不能用奇襲把黑牌當過河拆橋")
    @Test
    public void qiXiConversionRejectedInDiscardPhase() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer(A);
        Player b = game.getPlayer("player-b");
        b.getHand().addCardToHand(List.of(new Kill(BH0049)));
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS8021), new Kill(BH0036),
                new Kill(BC0062), new Kill(BC0075)));
        game.finishAction(A);

        assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect(A, "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), "player-b"));
        assertEquals(5, a.getHandSize());
        assertEquals(1, b.getHandSize());
    }
}
