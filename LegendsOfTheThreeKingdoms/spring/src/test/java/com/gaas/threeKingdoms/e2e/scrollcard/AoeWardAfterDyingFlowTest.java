package com.gaas.threeKingdoms.e2e.scrollcard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.scrollcard.ArrowBarrage;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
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

/** 南蠻／萬箭中有人瀕死，結算後要先問無懈可擊。每個 request 都經過 MongoDB 存取，確認 reload 後也走得完。 */
public class AoeWardAfterDyingFlowTest extends AbstractBaseIntegrationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @DisplayName("南蠻：b 死亡 → 推播先問無懈，放棄後才問 c 出殺，之後能結束回合")
    @Test
    public void barbarianInvasion() throws Exception {
        playThrough(new BarbarianInvasion(SS7007), "AskKillEvent");
    }

    @DisplayName("萬箭：b 死亡 → 推播先問無懈，放棄後才問 c 出閃，之後能結束回合")
    @Test
    public void arrowBarrage() throws Exception {
        playThrough(new ArrowBarrage(SHA040), "AskDodgeEvent");
    }

    private void playThrough(HandCard aoe, String askCardEvent) throws Exception {
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, aoe);
        Player playerB = createPlayer("player-b", 1, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Ward(SSJ011));
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        repository.save(game);

        play("player-a", "player-a", aoe.getId(), PlayType.ACTIVE.getPlayType());
        skipWard(); // 整張牌
        skipWard(); // 對 b 的效果
        play("player-b", "player-a", "", "skip"); // b 扣血瀕死
        play("player-a", "player-b", "", "skip");
        play("player-b", "player-b", "", "skip");
        play("player-c", "player-b", "", "skip");
        mockMvcUtil.playCard(gameId, "player-d", "player-b", "", "skip").andExpect(status().isOk());

        List<String> pushToD = eventNames("player-d");
        assertTrue(pushToD.contains("AskPlayWardEvent"), "有無懈的 d 要被問：" + pushToD);
        assertFalse(pushToD.contains(askCardEvent), "無懈問完才問出牌：" + pushToD);
        assertTrue(eventNames("player-c").contains("WaitForWardEvent"));
        websocketUtil.popAllPlayerMessage();

        mockMvcUtil.playWardCard(gameId, "player-d", "", "skip").andExpect(status().isOk());
        assertTrue(eventNames("player-c").contains(askCardEvent));
        websocketUtil.popAllPlayerMessage();

        play("player-c", "player-a", "", "skip");
        skipWard(); // 對 d 的效果
        play("player-d", "player-a", "", "skip");

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(3, saved.getPlayer("player-c").getHP());
        assertEquals(3, saved.getPlayer("player-d").getHP());
        assertTrue(saved.getTopBehavior().isEmpty());
        mockMvcUtil.finishAction(gameId, "player-a").andExpect(status().isOk());
    }

    private void play(String playerId, String targetPlayerId, String cardId, String playType) throws Exception {
        mockMvcUtil.playCard(gameId, playerId, targetPlayerId, cardId, playType).andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();
    }

    private void skipWard() throws Exception {
        mockMvcUtil.playWardCard(gameId, "player-d", "", "skip").andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();
    }

    private List<String> eventNames(String playerId) throws Exception {
        List<String> names = new ArrayList<>();
        JsonNode push = objectMapper.readTree(websocketUtil.getValue(playerId));
        push.get("events").forEach(e -> names.add(e.get("event").asText()));
        return names;
    }
}
