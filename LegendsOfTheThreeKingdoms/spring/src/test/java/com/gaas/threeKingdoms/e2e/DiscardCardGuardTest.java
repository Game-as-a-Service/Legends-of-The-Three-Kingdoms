package com.gaas.threeKingdoms.e2e;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 棄牌 endpoint 防呆：只有回合玩家在棄牌階段、沒有結算進行中、剛好棄需棄張數的自己手牌時才接受。
 * 原本任何人送 {@code []} 都能直接結束當前玩家的回合。
 */
public class DiscardCardGuardTest extends AbstractBaseIntegrationTest {

    private static final List<String> ALL_PLAYERS = List.of("player-a", "player-b", "player-c", "player-d");

    /** a 甘寧 HP 4，手牌 殺x4 + 閃x1，處於出牌階段；其他玩家皆為甘寧。 */
    private void givenPlayerAInActionPhaseWithFiveCards() {
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008), new Kill(BS9009), new Kill(BH0036), new Kill(BC4056), new Dodge(BHK039));
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Kill(BS0010));
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        repository.save(game);
    }

    private ResultActions discard(String body) throws Exception {
        return mockMvc.perform(post("/api/games/" + gameId + "/player:discardCards")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void assertNoBroadcast() {
        for (String playerId : ALL_PLAYERS) {
            assertNull(websocketUtil.pollNow(playerId), playerId + " 不應收到任何推播");
        }
    }

    private void assertStillPlayerARound(RoundPhase phase, int handSize) {
        Game game = repository.findById(gameId).orElseThrow();
        assertEquals("player-a", game.getCurrentRoundPlayer().getId(), "回合不能往下走");
        assertEquals(phase, game.getCurrentRoundPhase());
        assertEquals(handSize, game.getPlayer("player-a").getHandSize(), "手牌不能被動到");
        assertEquals(1, game.getPlayer("player-b").getHandSize());
    }

    @DisplayName("出牌階段、手牌未超過上限時送 [] 棄牌 → 400，回合不會結束、不廣播")
    @Test
    public void discardEmptyListDuringActionPhaseWithinHandLimit_returns400AndTurnDoesNotAdvance() throws Exception {
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, new Kill(BS8008));
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Kill(BS0010));
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        repository.save(game);

        // 原本：需棄 0 張 → [] 通過檢查 → RoundEndEvent + 換 B 回合
        discard("[]").andExpect(status().isBadRequest());

        assertStillPlayerARound(RoundPhase.Action, 1);
        assertNoBroadcast();
    }

    @DisplayName("出牌階段送 [] 棄牌 → 400，回合不會結束、不廣播")
    @Test
    public void discardEmptyListDuringActionPhase_returns400AndTurnDoesNotAdvance() throws Exception {
        givenPlayerAInActionPhaseWithFiveCards();

        discard("[]").andExpect(status().isBadRequest());
        discard("{\"playerId\": \"player-b\", \"cardIds\": []}").andExpect(status().isBadRequest());
        discard("[\"BHK039\"]").andExpect(status().isBadRequest());

        assertStillPlayerARound(RoundPhase.Action, 5);
        assertNoBroadcast();
    }

    @DisplayName("棄牌階段：非回合玩家 / 張數不符 / 非自己手牌 → 400；回合玩家剛好棄 1 張 → 換 B 回合")
    @Test
    public void discardPhaseRejectsInvalidRequestsThenAcceptsExactDiscard() throws Exception {
        givenPlayerAInActionPhaseWithFiveCards();
        mockMvcUtil.finishAction(gameId, "player-a").andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();
        assertStillPlayerARound(RoundPhase.Discard, 5);

        discard("{\"playerId\": \"player-b\", \"cardIds\": [\"BS0010\"]}").andExpect(status().isBadRequest());
        discard("{\"playerId\": \"player-b\", \"cardIds\": [\"BHK039\"]}").andExpect(status().isBadRequest());
        discard("[]").andExpect(status().isBadRequest());
        discard("[\"BHK039\", \"BS8008\"]").andExpect(status().isBadRequest());
        discard("[\"BS0010\"]").andExpect(status().isBadRequest());
        discard("[\"NOT_A_CARD\"]").andExpect(status().isBadRequest());
        assertStillPlayerARound(RoundPhase.Discard, 5);
        assertNoBroadcast();

        discard("{\"playerId\": \"player-a\", \"cardIds\": [\"BHK039\"]}").andExpect(status().isOk());

        Game after = repository.findById(gameId).orElseThrow();
        assertEquals("player-b", after.getCurrentRoundPlayer().getId());
        assertEquals(4, after.getPlayer("player-a").getHandSize());
        assertTrue(after.getPlayer("player-a").getHand().getCard("BHK039").isEmpty());
    }

    @DisplayName("舊前端格式（只送 cardId 陣列）在棄牌階段仍可正常棄牌")
    @Test
    public void legacyArrayBodyStillWorksInDiscardPhase() throws Exception {
        givenPlayerAInActionPhaseWithFiveCards();
        mockMvcUtil.finishAction(gameId, "player-a").andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();

        discard("[\"BHK039\"]").andExpect(status().isOk());

        Game after = repository.findById(gameId).orElseThrow();
        assertEquals("player-b", after.getCurrentRoundPlayer().getId());
        assertEquals(4, after.getPlayer("player-a").getHandSize());
    }
}
