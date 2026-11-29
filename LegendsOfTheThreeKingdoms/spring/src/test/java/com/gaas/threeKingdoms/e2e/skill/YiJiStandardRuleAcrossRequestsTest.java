package com.gaas.threeKingdoms.e2e.skill;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.skill.wei.YiJiSkill;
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
 * 遺計（標準版）跨請求：受傷 → ACCEPT（觀看）→ DISTRIBUTE（分牌），每一步之間都經 MongoDB 存取；
 * 觀看的牌 id 只推給郭嘉，分牌結果只推給郭嘉與該接收者。
 * 座位 A（劉備，出殺）→ B（郭嘉）→ C → D；堆頂 = BH2028、BH3029。
 */
public class YiJiStandardRuleAcrossRequestsTest extends AbstractBaseIntegrationTest {

    private static final String TOP1 = BH2028.getCardId();
    private static final String TOP2 = BH3029.getCardId();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private void givenGuoJiaHitByKill() throws Exception {
        Player playerA = createPlayer("player-a", 4, General.劉備, HealthStatus.ALIVE, Role.MONARCH, new Kill(BS8008));
        Player playerB = createPlayer("player-b", 3, General.郭嘉, HealthStatus.ALIVE, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.孫權, HealthStatus.ALIVE, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.孫權, HealthStatus.ALIVE, Role.MINISTER);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        Deck deck = new Deck();
        deck.add(List.of(new Kill(BS9009), new Peach(BH3029), new Dodge(BH2028)));
        game.setDeck(deck);
        repository.save(game);

        mockMvcUtil.playCard(gameId, "player-a", "player-b", "BS8008", PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        mockMvcUtil.playCard(gameId, "player-b", "player-a", "", "skip")
                .andExpect(status().isOk());
    }

    @DisplayName("ACCEPT 與 DISTRIBUTE 分兩個請求（中間經 MongoDB reload）：觀看的牌與剩餘狀態都還原，分牌正確")
    @Test
    public void acceptThenDistributeAcrossRequests() throws Exception {
        givenGuoJiaHitByKill();
        Game asked = repository.findById(gameId).orElseThrow();
        assertEquals(2, asked.getPlayer("player-b").getHP());
        assertEquals("player-b", asked.getCurrentRound().getActivePlayer().getId());

        mockMvcUtil.useSkillEffect(gameId, "player-b", "遺計", "ACCEPT", null, null).andExpect(status().isOk());

        Game peeking = repository.findById(gameId).orElseThrow();
        WaitingSkillEffectBehavior waiting = assertInstanceOf(WaitingSkillEffectBehavior.class, peeking.peekTopBehavior());
        assertEquals("遺計", waiting.getSkillName());
        assertEquals(YiJiSkill.STAGE_DISTRIBUTE, waiting.getParam(YiJiSkill.PARAM_STAGE));
        assertEquals(List.of(TOP1, TOP2), waiting.getParam(YiJiSkill.PARAM_PEEKED_CARD_IDS));
        assertEquals(3, peeking.getDeck().size(), "只觀看，牌仍在牌堆");
        assertEquals("player-b", peeking.getCurrentRound().getActivePlayer().getId());

        // 不合法的分牌（非觀看的牌）被拒，狀態不變
        mockMvcUtil.useSkillEffectWithTargets(gameId, "player-b", "遺計", "DISTRIBUTE",
                        List.of(TOP1, BS9009.getCardId()), List.of("player-b", "player-c"))
                .andExpect(status().is4xxClientError());
        Game unchanged = repository.findById(gameId).orElseThrow();
        assertEquals(3, unchanged.getDeck().size());
        assertEquals(0, unchanged.getPlayer("player-b").getHandSize());
        assertInstanceOf(WaitingSkillEffectBehavior.class, unchanged.peekTopBehavior());

        mockMvcUtil.useSkillEffectWithTargets(gameId, "player-b", "遺計", "DISTRIBUTE",
                        List.of(TOP1, TOP2), List.of("player-c", "player-b"))
                .andExpect(status().isOk());

        Game done = repository.findById(gameId).orElseThrow();
        assertEquals(List.of(TOP1), done.getPlayer("player-c").getHand().getCards().stream().map(HandCard::getId).toList());
        assertEquals(List.of(TOP2), done.getPlayer("player-b").getHand().getCards().stream().map(HandCard::getId).toList());
        assertEquals(1, done.getDeck().size());
        assertTrue(done.getTopBehavior().isEmpty());
        assertEquals("player-a", done.getCurrentRound().getActivePlayer().getId(), "結算後回到出牌者");
    }

    @DisplayName("分牌詢問：只有郭嘉收到觀看的兩張 id，其他玩家 dataCardIds 為空且整則推播不洩漏")
    @Test
    public void peekedCardIdsOnlyPushedToGuoJia() throws Exception {
        givenGuoJiaHitByKill();
        websocketUtil.popAllPlayerMessage();

        mockMvcUtil.useSkillEffect(gameId, "player-b", "遺計", "ACCEPT", null, null).andExpect(status().isOk());

        JsonNode own = innerEvent(pushOf("player-b", "AskSkillEffectEvent"), "AskSkillEffectEvent");
        assertEquals("遺計", own.get("data").get("skillName").asText());
        assertEquals(List.of(TOP1, TOP2), objectMapper.convertValue(own.get("data").get("dataCardIds"), List.class));
        assertEquals(List.of("DISTRIBUTE"), objectMapper.convertValue(own.get("data").get("options"), List.class));

        for (String playerId : List.of("player-a", "player-c", "player-d")) {
            JsonNode push = pushOf(playerId, "AskSkillEffectEvent");
            JsonNode ask = innerEvent(push, "AskSkillEffectEvent");
            assertEquals("遺計", ask.get("data").get("skillName").asText());
            assertEquals(0, ask.get("data").get("dataCardIds").size(), playerId + " 不應看到遺計觀看的牌");
            assertNoLeak(push, playerId, List.of(TOP1, TOP2));
        }
    }

    @DisplayName("分牌結果：接收者看得到自己拿到的牌，其他人（非郭嘉）看不到")
    @Test
    public void distributeResultVisibleOnlyToGuoJiaAndRecipient() throws Exception {
        givenGuoJiaHitByKill();
        mockMvcUtil.useSkillEffect(gameId, "player-b", "遺計", "ACCEPT", null, null).andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();

        mockMvcUtil.useSkillEffectWithTargets(gameId, "player-b", "遺計", "DISTRIBUTE",
                        List.of(TOP1, TOP2), List.of("player-c", "player-c"))
                .andExpect(status().isOk());

        JsonNode own = innerEvent(pushOf("player-b", "SkillEffectEvent"), "SkillEffectEvent");
        assertEquals(List.of(TOP1, TOP2), objectMapper.convertValue(own.get("data").get("dataCardIds"), List.class));
        assertEquals("player-c", own.get("data").get("dataPlayerId").asText());

        JsonNode recipient = innerEvent(pushOf("player-c", "SkillEffectEvent"), "SkillEffectEvent");
        assertEquals(List.of(TOP1, TOP2), objectMapper.convertValue(recipient.get("data").get("dataCardIds"), List.class),
                "接收者看得到自己拿到的牌");

        for (String playerId : List.of("player-a", "player-d")) {
            JsonNode push = pushOf(playerId, "SkillEffectEvent");
            JsonNode effect = innerEvent(push, "SkillEffectEvent");
            assertEquals(0, effect.get("data").get("dataCardIds").size(), playerId);
            assertEquals("player-c", effect.get("data").get("dataPlayerId").asText(), playerId + " 仍知道給了誰");
            assertTrue(effect.get("message").asText().contains("孫權"), effect.get("message").asText());
            assertNoLeak(push, playerId, List.of(TOP1, TOP2));
        }
    }

    private void assertNoLeak(JsonNode push, String playerId, List<String> ids) {
        String eventsJson = push.get("events").toString();
        for (String id : ids) {
            assertFalse(eventsJson.contains(id), playerId + " 的 events 洩漏了遺計的牌 " + id + "：" + eventsJson);
        }
    }

    /**
     * 逐一 poll 該玩家 queue，直到某則推播的 events[] 含指定 event（且為本步驟的那一則：
     * 分牌詢問 = options 含 DISTRIBUTE；分牌結果 = 帶 dataPlayerId；略過前一步殘留的推播）。
     */
    private JsonNode pushOf(String playerId, String eventName) throws Exception {
        for (int attempt = 0; attempt < 20; attempt++) {
            String message = websocketUtil.getValue(playerId);
            if (message == null) {
                break;
            }
            JsonNode node = objectMapper.readTree(message);
            JsonNode inner = node.has("events") ? innerEventOrNull(node, eventName) : null;
            if (inner != null && isThisStep(inner)) {
                return node;
            }
        }
        fail(playerId + " 未收到 " + eventName);
        return null;
    }

    private static boolean isThisStep(JsonNode inner) {
        JsonNode data = inner.get("data");
        if ("AskSkillEffectEvent".equals(inner.get("event").asText())) {
            return data.get("options") != null && data.get("options").toString().contains("DISTRIBUTE");
        }
        return data.hasNonNull("dataPlayerId");
    }

    private JsonNode innerEvent(JsonNode push, String eventName) {
        JsonNode found = innerEventOrNull(push, eventName);
        assertNotNull(found);
        return found;
    }

    private JsonNode innerEventOrNull(JsonNode push, String eventName) {
        for (JsonNode inner : push.get("events")) {
            if (inner.has("event") && eventName.equals(inner.get("event").asText())) {
                return inner;
            }
        }
        return null;
    }
}
