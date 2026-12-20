package com.gaas.threeKingdoms.e2e.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 制衡（標準版）出牌階段限一次：次數記在 Round.usedOncePerTurnSkills，必須跨 HTTP 請求（MongoDB 重建）仍有效。
 * a = 孫權（回合主、出牌階段）；b/c/d = 甘寧。
 */
public class ZhiHengOncePerPhaseTest extends AbstractBaseIntegrationTest {

    private Game givenGame(Player a) {
        Player b = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player c = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL);
        Player d = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(a, b, c, d), a);
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        return game;
    }

    @DisplayName("制衡後另一個請求再制衡 → 400，MongoDB 中手牌不變")
    @Test
    public void secondZhiHengAcrossRequestsRejected() throws Exception {
        Player a = createPlayer("player-a", 4, General.孫權, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008), new Kill(BS8021));
        repository.save(givenGame(a));

        mockMvcUtil.useSkillEffect(gameId, "player-a", "制衡", "ACCEPT", List.of(BS8008.getCardId()), null)
                .andExpect(status().isOk());

        Game afterFirst = repository.findById(gameId).orElseThrow();
        assertTrue(afterFirst.getCurrentRound().getUsedOncePerTurnSkills().contains("制衡"), "次數旗標有存進 MongoDB");
        List<String> handAfterFirst = afterFirst.getPlayer("player-a").getHand().getCards().stream()
                .map(c -> c.getId()).toList();
        assertEquals(2, handAfterFirst.size());

        mockMvcUtil.useSkillEffect(gameId, "player-a", "制衡", "ACCEPT", List.of(handAfterFirst.get(0)), null)
                .andExpect(status().isBadRequest());

        Game afterSecond = repository.findById(gameId).orElseThrow();
        assertEquals(handAfterFirst, afterSecond.getPlayer("player-a").getHand().getCards().stream()
                .map(c -> c.getId()).toList(), "第二次制衡被拒絕，手牌不變");
    }

    @DisplayName("結束出牌進入棄牌階段後制衡 → 400")
    @Test
    public void zhiHengInDiscardPhaseRejected() throws Exception {
        Player a = createPlayer("player-a", 4, General.孫權, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008), new Kill(BS8021), new Kill(BH0036), new Kill(BH0049),
                new Kill(BC0062), new Kill(BC0075));
        repository.save(givenGame(a));

        mockMvcUtil.finishAction(gameId, "player-a").andExpect(status().isOk());
        assertEquals(RoundPhase.Discard, repository.findById(gameId).orElseThrow().getCurrentRoundPhase());

        mockMvcUtil.useSkillEffect(gameId, "player-a", "制衡", "ACCEPT", List.of(BS8008.getCardId()), null)
                .andExpect(status().isBadRequest());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(6, saved.getPlayer("player-a").getHandSize());
        assertFalse(saved.getCurrentRound().getUsedOncePerTurnSkills().contains("制衡"));
    }
}
