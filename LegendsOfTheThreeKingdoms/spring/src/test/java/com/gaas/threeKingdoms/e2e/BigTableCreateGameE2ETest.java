package com.gaas.threeKingdoms.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.utils.ShuffleWrapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.http.MediaType;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 6 人局建局（先前 RoleCard.ROLES 只有 4/5 人 → 6 人 assignRoles NPE）。
 * 走完建局 → 主公選將 → 其他 5 人選將 → InitialEndEvent 開局。
 */
public class BigTableCreateGameE2ETest extends AbstractBaseIntegrationTest {

    private static final List<String> SIX_PLAYERS =
            List.of("player-a", "player-b", "player-c", "player-d", "player-e", "player-f");

    private final ObjectMapper objectMapper = new ObjectMapper();

    @DisplayName("6 人局：建局、選將（每人 3 張不重複）、開局由主公先行")
    @Test
    public void sixPlayerGameCanBeCreatedAndStarted() throws Exception {
        // shuffle 關掉 → player-a 主公
        try (MockedStatic<ShuffleWrapper> mocked = Mockito.mockStatic(ShuffleWrapper.class)) {
            mocked.when(() -> ShuffleWrapper.shuffle(Mockito.anyList())).thenAnswer(inv -> null);
            mockMvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "gameId": "%s", "players": ["player-a","player-b","player-c","player-d","player-e","player-f"] }
                                    """.formatted(gameId)))
                    .andExpect(status().isOk());
        }

        JsonNode createGame = pollUntilEvent("player-f", "createGameEvent");
        assertEquals(6, createGame.get("data").get("seats").size());
        JsonNode monarchOffer = pollUntilEvent("player-a", "getGeneralCardEvent");
        assertTrue(monarchOffer.get("data").toString().contains(General.劉備.getGeneralId()));
        websocketUtil.popAllPlayerMessage();

        mockMvc.perform(post("/api/games/" + gameId + "/player:monarchChooseGeneral")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "playerId": "player-a", "generalId": "SHU001" }
                                """))
                .andExpect(status().isOk());

        Map<String, List<String>> offers = new LinkedHashMap<>();
        for (String playerId : SIX_PLAYERS.subList(1, 6)) {
            JsonNode offer = pollUntilEvent(playerId, "getGeneralCardEventByOthers");
            List<String> ids = new ArrayList<>();
            offer.get("data").forEach(n -> ids.add(n.asText()));
            assertEquals(3, ids.size(), playerId + " 應有 3 張可選武將");
            offers.put(playerId, ids);
        }
        List<String> allOffered = offers.values().stream().flatMap(List::stream).toList();
        assertEquals(allOffered.size(), new HashSet<>(allOffered).size(), "其他玩家的武將不得重複");
        assertFalse(allOffered.contains(General.劉備.getGeneralId()));
        websocketUtil.popAllPlayerMessage();

        for (Map.Entry<String, List<String>> entry : offers.entrySet()) {
            List<String> ids = entry.getValue();
            String pick = ids.contains(General.甘寧.getGeneralId()) ? General.甘寧.getGeneralId() : ids.get(0);
            mockMvc.perform(post("/api/games/" + gameId + "/player:otherChooseGeneral")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "playerId": "%s", "generalId": "%s" }
                                    """.formatted(entry.getKey(), pick)))
                    .andExpect(status().isOk());
        }

        for (String playerId : SIX_PLAYERS) {
            JsonNode initialEnd = pollUntilEvent(playerId, "InitialEndEvent");
            JsonNode data = initialEnd.get("data");
            assertEquals(6, data.get("seats").size(), playerId + " 應看到 6 個座位");
            assertEquals("player-a", data.get("round").get("currentRoundPlayer").asText());
            assertEquals("Normal", data.get("gamePhase").asText());
        }
    }

    @DisplayName("9 人局：回 400 IllegalArgumentException 且訊息清楚（不是 NPE）")
    @Test
    public void ninePlayerGameIsRejected() throws Exception {
        mockMvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "gameId": "%s", "players": ["p1","p2","p3","p4","p5","p6","p7","p8","p9"] }
                                """.formatted(gameId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("IllegalArgumentException"))
                .andExpect(jsonPath("$.message").value("不支援 9 人局，玩家人數必須介於 4 到 8 人之間"));
    }

    /** 逐一 poll 該玩家 queue 直到收到指定 event（STOMP 順序不保證；未命中訊息丟棄）。 */
    private JsonNode pollUntilEvent(String playerId, String eventName) throws Exception {
        for (int attempt = 0; attempt < 12; attempt++) {
            String message = websocketUtil.getValue(playerId);
            if (message == null) {
                break;
            }
            JsonNode node = objectMapper.readTree(message);
            if (node.has("event") && eventName.equals(node.get("event").asText())) {
                return node;
            }
        }
        fail(playerId + " 未收到 " + eventName);
        return null;
    }
}
