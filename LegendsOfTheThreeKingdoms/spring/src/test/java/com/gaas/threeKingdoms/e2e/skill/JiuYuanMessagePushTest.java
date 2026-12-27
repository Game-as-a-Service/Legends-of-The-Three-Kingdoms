package com.gaas.threeKingdoms.e2e.skill;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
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
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 前端右側紀錄直接顯示事件層 message，所以要驗證推播內容。 */
public class JiuYuanMessagePushTest extends AbstractBaseIntegrationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @DisplayName("孫尚香出桃救主公孫權 → 每位玩家的推播都有救援的說明")
    @Test
    public void jiuYuanMessageIsPushedToEveryPlayer() throws Exception {
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Kill(BS8008));
        Player playerB = createPlayer("player-b", 4, General.孫權, HealthStatus.ALIVE, Role.MONARCH);
        playerB.getBloodCard().setHp(1); // 上限維持 4，只有目前體力是 1
        Player playerC = createPlayer("player-c", 3, General.孫尚香, HealthStatus.ALIVE, Role.MINISTER, new Peach(BH3029));
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        repository.save(game);

        mockMvcUtil.playCard(gameId, "player-a", "player-b", "BS8008", PlayType.ACTIVE.getPlayType()).andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();
        for (String playerId : List.of("player-b", "player-a", "player-b")) { // b 不出閃 → 求桃 a、b 放棄
            mockMvcUtil.playCard(gameId, playerId, "player-b", "", "skip")
                    .andExpect(status().isOk());
            websocketUtil.popAllPlayerMessage();
        }
        mockMvcUtil.playCard(gameId, "player-c", "player-b", "BH3029", PlayType.ACTIVE.getPlayType()).andExpect(status().isOk());

        for (String playerId : List.of("player-a", "player-b", "player-c", "player-d")) {
            JsonNode push = objectMapper.readTree(websocketUtil.getValue(playerId));
            List<String> messages = new ArrayList<>();
            push.get("events").forEach(e -> messages.add(e.get("event").asText() + "|" + e.get("message").asText()));
            assertTrue(messages.contains("SkillEffectEvent|孫權 發動救援：桃多回復 1 點體力"), playerId + " 收到 " + messages);
        }
        assertEquals(2, repository.findById(gameId).orElseThrow().getPlayer("player-b").getHP());
    }
}
