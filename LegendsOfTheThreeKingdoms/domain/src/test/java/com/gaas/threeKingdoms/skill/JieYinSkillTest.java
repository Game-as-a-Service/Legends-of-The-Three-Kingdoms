package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.GameStatusEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 結姻（標準版）：出牌階段限一次，棄置兩張手牌並選擇一名已受傷的男性角色，你與其各回復 1 點體力。
 * 場地：a = 孫尚香（回合主）；b = 馬超（男）；c = 甄姬（女）；d = 甘寧（男）。BloodCard 皆為 4。
 */
public class JieYinSkillTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static final List<String> CARDS = List.of(BS8008.getCardId(), BH3029.getCardId());

    private Game givenGame() {
        Game game = createGame(General.孫尚香, General.馬超, General.甄姬, General.甘寧);
        game.getPlayer("player-a").getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029)));
        return game;
    }

    private void assertNothingDiscarded(Game game) {
        Player a = game.getPlayer("player-a");
        assertEquals(2, a.getHandSize(), "被拒絕時不能棄牌");
        assertFalse(game.getGraveyard().contains(BS8008.getCardId()));
        assertFalse(game.getGraveyard().contains(BH3029.getCardId()));
        assertFalse(game.getCurrentRound().getUsedOncePerTurnSkills().contains("結姻"), "被拒絕時不能消耗次數");
    }

    @DisplayName("選擇受傷的男性角色 → 棄 2 張手牌，自己與目標各回 1；其他人不變；訊息用武將名")
    @Test
    public void chosenWoundedMaleHeals() {
        Game game = givenGame();
        Player a = game.getPlayer("player-a");
        a.getBloodCard().setHp(2);
        game.getPlayer("player-b").getBloodCard().setHp(3);
        game.getPlayer("player-d").getBloodCard().setHp(1); // 傷更重，但沒被選

        List<DomainEvent> events = game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-b");

        assertEquals(3, a.getHP());
        assertEquals(4, game.getPlayer("player-b").getHP(), "選擇的 b 回 1");
        assertEquals(1, game.getPlayer("player-d").getHP(), "沒被選的 d 不變");
        assertEquals(0, a.getHandSize());
        assertTrue(game.getGraveyard().contains(BS8008.getCardId()));
        assertTrue(game.getGraveyard().contains(BH3029.getCardId()));

        SkillEffectEvent effect = events.stream().filter(e -> e instanceof SkillEffectEvent)
                .map(e -> (SkillEffectEvent) e).findFirst().orElseThrow();
        assertEquals("player-b", effect.getDataPlayerId());
        assertTrue(events.stream().anyMatch(e -> e instanceof GameStatusEvent
                && "孫尚香 發動結姻：與 馬超 各回復 1 點體力".equals(e.getMessage())));
    }

    @DisplayName("孫尚香未受傷 → 只有目標回 1，自己不超過上限")
    @Test
    public void selfNotWoundedOnlyTargetHeals() {
        Game game = givenGame();
        game.getPlayer("player-b").getBloodCard().setHp(2);

        game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-b");

        assertEquals(4, game.getPlayer("player-a").getHP());
        assertEquals(3, game.getPlayer("player-b").getHP());
    }

    @DisplayName("選擇女性角色 → 400，且不棄牌")
    @Test
    public void femaleTargetRejected() {
        Game game = givenGame();
        game.getPlayer("player-c").getBloodCard().setHp(1);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-c"));
        assertEquals(1, game.getPlayer("player-c").getHP());
        assertNothingDiscarded(game);
    }

    @DisplayName("選擇未受傷的男性角色 → 400，且不棄牌")
    @Test
    public void unwoundedTargetRejected() {
        Game game = givenGame();
        game.getPlayer("player-a").getBloodCard().setHp(2);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-b"));
        assertEquals(2, game.getPlayer("player-a").getHP());
        assertNothingDiscarded(game);
    }

    @DisplayName("選擇自己 → 400，且不棄牌")
    @Test
    public void selfTargetRejected() {
        Game game = givenGame();
        game.getPlayer("player-a").getBloodCard().setHp(2);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-a"));
        assertEquals(2, game.getPlayer("player-a").getHP());
        assertNothingDiscarded(game);
    }

    @DisplayName("選擇已死亡角色 → 400，且不棄牌")
    @Test
    public void deadTargetRejected() {
        Game game = givenGame();
        Player b = game.getPlayer("player-b");
        b.getBloodCard().setHp(0);
        b.setHealthStatus(HealthStatus.DEATH);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-b"));
        assertEquals(0, b.getHP());
        assertNothingDiscarded(game);
    }

    @DisplayName("選擇不存在的角色 → 400，且不棄牌")
    @Test
    public void unknownTargetRejected() {
        Game game = givenGame();

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-x"));
        assertNothingDiscarded(game);
    }

    @DisplayName("舊版前端不帶目標 → 退回傷最重的受傷男性角色（傷更重的女性不算）")
    @Test
    public void noTargetFallsBackToMostWoundedMale() {
        Game game = givenGame();
        game.getPlayer("player-b").getBloodCard().setHp(3);
        game.getPlayer("player-c").getBloodCard().setHp(1); // 女性、傷最重
        game.getPlayer("player-d").getBloodCard().setHp(2); // 男性中傷最重

        game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, null);

        assertEquals(1, game.getPlayer("player-c").getHP(), "女性不能被選");
        assertEquals(3, game.getPlayer("player-d").getHP(), "d 回 1");
        assertEquals(3, game.getPlayer("player-b").getHP(), "b 不變");
    }

    @DisplayName("舊版前端不帶目標、沒有受傷的男性角色（只有女性受傷）→ 拒絕，且不棄牌")
    @Test
    public void noTargetAndNoWoundedMaleRejected() {
        Game game = givenGame();
        game.getPlayer("player-a").getBloodCard().setHp(2);
        game.getPlayer("player-c").getBloodCard().setHp(1);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, ""));
        assertEquals(2, game.getPlayer("player-a").getHP());
        assertEquals(1, game.getPlayer("player-c").getHP());
        assertNothingDiscarded(game);
    }

    @DisplayName("每回合限一次")
    @Test
    public void oncePerTurn() {
        Game game = givenGame();
        Player a = game.getPlayer("player-a");
        game.getPlayer("player-b").getBloodCard().setHp(2);
        game.playerUseSkillEffect("player-a", "結姻", "ACCEPT", CARDS, "player-b");

        a.getHand().addCardToHand(Arrays.asList(new Kill(BS9009), new Peach(BH4030)));
        assertThrows(IllegalStateException.class, () ->
                game.playerUseSkillEffect("player-a", "結姻", "ACCEPT",
                        List.of(BS9009.getCardId(), BH4030.getCardId()), "player-b"));
        assertEquals(3, game.getPlayer("player-b").getHP());
        assertEquals(2, a.getHandSize());
    }
}
