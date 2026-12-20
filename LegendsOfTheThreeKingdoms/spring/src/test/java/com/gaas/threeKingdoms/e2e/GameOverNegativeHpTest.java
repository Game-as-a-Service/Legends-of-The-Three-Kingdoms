package com.gaas.threeKingdoms.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.SS3003;
import static com.gaas.threeKingdoms.handcard.PlayCard.SSA014;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HP 沒有下限：1 HP 主公被閃電（3 點）打到 -2，全員不出桃。
 * 修正前遊戲結束訊息以 HP == 0 反查死者 → NoSuchElementException，最後一個不出桃的請求失敗、遊戲永遠結束不了。
 * 每一步都是獨立 HTTP 請求（經 MongoDB reload）。
 */
public class GameOverNegativeHpTest extends AbstractBaseIntegrationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @DisplayName("1 HP 主公被閃電打到 -2、無人救 → 遊戲結束，反賊獲勝")
    @Test
    public void givenMonarchAt1Hp_WhenLightningDeals3AndNobodySaves_ThenGameOverRebelsWin() throws Exception {
        Player playerA = createPlayer("player-a", 1, General.甘寧, HealthStatus.ALIVE, Role.MONARCH);
        playerA.addDelayScrollCard(new Lightning(SSA014));
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerD);
        List<HandCard> deck = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            deck.add(new Dismantle(SS3003)); // 黑桃 3：閃電命中
        }
        game.setDeck(new Deck(deck));
        repository.save(game);

        // d 結束回合 → a 回合開始閃電命中 → a HP -2 瀕死
        mockMvcUtil.finishAction(gameId, "player-d").andExpect(status().isOk());
        assertEquals(-2, repository.findById(gameId).orElseThrow().getPlayer("player-a").getHP());

        // 求桃從當前回合角色 a 開始，全部不出
        for (String playerId : List.of("player-a", "player-b", "player-c", "player-d")) {
            websocketUtil.popAllPlayerMessage();
            mockMvcUtil.playCard(gameId, playerId, "player-a", "", "skip").andExpect(status().isOk());
        }

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals("GameOver", saved.getGamePhase().getPhaseName());

        for (String playerId : List.of("player-a", "player-b", "player-c", "player-d")) {
            JsonNode push = objectMapper.readTree(websocketUtil.getValue(playerId));
            JsonNode gameOver = null;
            for (JsonNode event : push.get("events")) {
                if ("GameOverEvent".equals(event.get("event").asText())) {
                    gameOver = event;
                }
            }
            assertNotNull(gameOver, playerId + " 應收到 GameOverEvent");
            JsonNode winners = gameOver.get("data").get("winners");
            assertEquals(1, winners.size());
            assertEquals("player-c", winners.get(0).asText());
        }
    }
}
