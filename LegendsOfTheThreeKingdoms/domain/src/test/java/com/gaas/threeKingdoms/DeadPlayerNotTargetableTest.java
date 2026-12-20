package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.handcard.scrollcard.Snatch;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.PassiveSkillTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 陣亡玩家已移出座位表，但 Game.getPlayer 仍查得到；原本沒有任何入口檢查「目標存活」，
 * 且 SeatingChart.calculateDistance 對不在座位表的人（indexOf = -1）算出 1 之類的小距離
 * → 殺 / 決鬥 / 順手牽羊 / 反間 都能指定死人，決鬥死掉的反賊還能重複領「殺反賊摸 3 張」。
 */
public class DeadPlayerNotTargetableTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    /** a = generalA（主公、回合主）；c = 反賊，已陣亡。 */
    private Game givenDeadRebel(General generalA) {
        Game game = createGame(generalA, General.甘寧, General.甘寧, General.甘寧);
        game.removeDyingPlayer(game.getPlayer("player-c"));
        return game;
    }

    private void assertNothingHappened(Game game, Player a, int handSize, int deckSize) {
        assertEquals(handSize, a.getHandSize(), "出牌者手牌不變");
        assertEquals(deckSize, game.getDeck().size(), "牌堆不變（沒有人摸牌）");
        assertTrue(game.getTopBehavior().isEmpty(), "沒有 behavior 被推進 stack");
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("殺 指定已陣亡的玩家 → 拒絕，本回合出殺次數不被吃掉")
    @Test
    public void killDeadPlayerRejected() {
        Game game = givenDeadRebel(General.甘寧);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Kill(BS9009));
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", BS9009.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));

        assertNothingHappened(game, a, handSize, deckSize);
        assertFalse(game.getCurrentRound().isShowKill(), "被拒絕的殺不計入出殺次數");
    }

    @DisplayName("決鬥 指定已陣亡的玩家 → 拒絕，狀態不變")
    @Test
    public void duelDeadPlayerRejected() {
        Game game = givenDeadRebel(General.甘寧);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Duel(SSA001));
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SSA001.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));

        assertNothingHappened(game, a, handSize, deckSize);
    }

    @DisplayName("回歸：對已陣亡的反賊出決鬥，不能再次觸發「殺反賊摸 3 張」")
    @Test
    public void duelDeadRebelCannotRetriggerReward() {
        Game game = givenDeadRebel(General.甘寧);
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new Duel(SSA001));
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();
        int deadHp = c.getHP();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SSA001.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));
        // 若誤收：反賊無殺 → 自動受傷 → 再次瀕死；之後沒人出桃 → 死亡結算，主公摸 3
        for (int i = 0; i < 4 && !game.getTopBehavior().isEmpty(); i++) {
            String active = game.getCurrentRound().getActivePlayer().getId();
            game.playerPlayCard(active, "", "player-c", PlayType.SKIP.getPlayType());
        }

        assertEquals(deadHp, c.getHP(), "死者不會再受傷");
        assertEquals(handSize, a.getHandSize(), "主公沒有再摸 3 張");
        assertEquals(deckSize, game.getDeck().size());
    }

    @DisplayName("順手牽羊 指定已陣亡的玩家（即使身上還有牌）→ 拒絕，狀態不變")
    @Test
    public void snatchDeadPlayerRejected() {
        Game game = givenDeadRebel(General.甘寧);
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new Snatch(SS3016));
        c.getHand().addCardToHand(new Peach(BH3029)); // 隔離「沒牌可拿」的檢查，只驗存活檢查
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SS3016.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));

        assertNothingHappened(game, a, handSize, deckSize);
        assertEquals(1, c.getHandSize());
    }

    @DisplayName("過河拆橋 指定已陣亡的玩家（即使身上還有牌）→ 拒絕")
    @Test
    public void dismantleDeadPlayerRejected() {
        Game game = givenDeadRebel(General.甘寧);
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new Dismantle(SS3003));
        c.getHand().addCardToHand(new Peach(BH3029));
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-a", SS3003.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));

        assertNothingHappened(game, a, handSize, deckSize);
    }

    @DisplayName("反間 指定已陣亡的玩家 → 拒絕，不消耗每回合一次")
    @Test
    public void fanJianDeadPlayerRejected() {
        Game game = givenDeadRebel(General.周瑜);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Kill(BS9009));
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "反間", "ACCEPT", List.of(), "player-c"));

        assertNothingHappened(game, a, handSize, deckSize);
        assertFalse(game.getCurrentRound().getUsedOncePerTurnSkills().contains("反間"));
    }

    @DisplayName("武聖 轉化殺 指定已陣亡的玩家 → 拒絕")
    @Test
    public void conversionKillDeadPlayerRejected() {
        Game game = givenDeadRebel(General.關羽);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Peach(BH3029));
        int handSize = a.getHandSize();
        int deckSize = game.getDeck().size();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "武聖", "KILL", List.of(BH3029.getCardId()), "player-c"));

        assertNothingHappened(game, a, handSize, deckSize);
        assertFalse(game.getCurrentRound().isShowKill());
    }

    @DisplayName("座位表：陣亡玩家不在攻擊／順手範圍；calculateDistance 對不在座位表的人直接報錯")
    @Test
    public void distanceToDeadPlayer() {
        Game game = givenDeadRebel(General.甘寧);
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");

        assertFalse(game.isInAttackRange(a, c));
        assertFalse(game.isInSnatchEffectRange(a, c));
        assertThrows(IllegalArgumentException.class, () -> game.getSeatingChart().calculateDistance(a, c));
        assertEquals(1, game.getSeatingChart().calculateDistance(a, game.getPlayer("player-d")));
    }
}
