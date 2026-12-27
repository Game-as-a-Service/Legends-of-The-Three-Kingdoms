package com.gaas.threeKingdoms.e2e;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.gamephase.Initial;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.utils.ShuffleWrapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 幾個玩家同一瞬間送出請求，每個人的操作都要算數。 */
public class SimultaneousRequestsTest extends AbstractBaseIntegrationTest {

    @RepeatedTest(10)
    @DisplayName("其他三人同時選將：三個都要記到，遊戲要開始")
    void chooseGeneralsTogether() throws Exception {
        try (MockedStatic<ShuffleWrapper> mocked = Mockito.mockStatic(ShuffleWrapper.class)) {
            mocked.when(() -> ShuffleWrapper.shuffle(Mockito.anyList())).thenAnswer(inv -> null);
            mockMvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON).content("""
                    { "gameId": "%s", "players": ["player-a","player-b","player-c","player-d"] }
                    """.formatted(gameId))).andExpect(status().isOk());
        }
        choose("monarchChooseGeneral", "player-a", "SHU001");

        allAtOnce(List.of(
                () -> choose("otherChooseGeneral", "player-b", "WU001"),
                () -> choose("otherChooseGeneral", "player-c", "WEI002"),
                () -> choose("otherChooseGeneral", "player-d", "SHU005")));

        Game game = repository.findById(gameId).orElseThrow();
        assertTrue(game.getPlayers().stream().allMatch(p -> p.getGeneralCard() != null), "三個人的選擇都要記到");
        assertFalse(game.getGamePhase() instanceof Initial, "全部選完就要開局");
    }

    @RepeatedTest(10)
    @DisplayName("三個人同時放棄無懈可擊：南蠻入侵要繼續，不能還在等人")
    void skipWardTogether() throws Exception {
        Player attacker = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, new BarbarianInvasion(SS7007));
        Game game = initGame(gameId, List.of(attacker,
                createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR, new Ward(SSJ011)),
                createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER, new Ward(SCQ077)),
                createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Ward(SCK078))), attacker);
        repository.save(game);
        mockMvcUtil.playCard(gameId, "player-a", "player-a", "SS7007", PlayType.ACTIVE.getPlayType()).andExpect(status().isOk());

        allAtOnce(List.of(
                () -> mockMvcUtil.playWardCard(gameId, "player-b", "", "skip").andReturn().getResponse().getStatus(),
                () -> mockMvcUtil.playWardCard(gameId, "player-c", "", "skip").andReturn().getResponse().getStatus(),
                () -> mockMvcUtil.playWardCard(gameId, "player-d", "", "skip").andReturn().getResponse().getStatus()));

        // 整張牌沒人無懈 → 輪到問「對 b 的效果」，三個人又都能回應
        for (String playerId : List.of("player-b", "player-c", "player-d")) {
            mockMvcUtil.playWardCard(gameId, playerId, "", "skip").andExpect(status().isOk());
        }
        mockMvcUtil.playCard(gameId, "player-b", "player-a", "", "skip").andExpect(status().isOk());
        assertEquals(3, repository.findById(gameId).orElseThrow().getPlayer("player-b").getHP());
    }

    private int choose(String action, String playerId, String generalId) throws Exception {
        return mockMvc.perform(post("/api/games/" + gameId + "/player:" + action).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"playerId\": \"%s\", \"generalId\": \"%s\" }".formatted(playerId, generalId)))
                .andReturn().getResponse().getStatus();
    }

    private static void allAtOnce(List<Callable<Integer>> requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.size());
        try {
            CyclicBarrier barrier = new CyclicBarrier(requests.size());
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> request : requests) {
                results.add(pool.submit(() -> {
                    barrier.await();
                    return request.call();
                }));
            }
            for (Future<Integer> result : results) {
                assertEquals(200, result.get());
            }
        } finally {
            pool.shutdown();
        }
    }
}
