package com.gaas.threeKingdoms.e2e.scrollcard.ward;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Snatch;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * 順手牽羊／過河拆橋（含奇襲）標準版順序：先問無懈，生效後才選牌 — 每一步都是獨立 HTTP 請求，
 * 中間經 MongoDB 存取重建 behavior stack（#209 教訓：跨請求狀態只能靠 BehaviorData 還原）。
 */
public class WardFirstThenChooseTargetCardFlowTest extends AbstractBaseIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final List<String> PLAYER_IDS = List.of("player-a", "player-b", "player-c", "player-d");

    /** 讀掉四人這一步的推播，回傳 player-a 收到的那則。 */
    private String drainAndGetPlayerA() {
        String playerA = null;
        for (String playerId : PLAYER_IDS) {
            String push = websocketUtil.getValue(playerId);
            if ("player-a".equals(playerId)) {
                playerA = push;
            }
        }
        return playerA;
    }

    private JsonNode findEvent(String pushJson, String eventName) throws Exception {
        for (JsonNode event : MAPPER.readTree(pushJson).get("events")) {
            if (eventName.equals(event.get("event").asText())) {
                return event;
            }
        }
        return null;
    }

    private void givenGame(Player playerA, Player playerB, Player playerC) {
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        repository.save(inActionPhase(initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA)));
    }

    @DisplayName("線上 bug：A 順手 B → B 無懈 → A 反制無懈 → 才詢問 A 選牌 → A 選 B 當下的第 0 張 → 拿到桃，B 打出的無懈沒有被複製")
    @Test
    public void snatch_targetWardCountered_chooseFromCurrentHandAcrossRequests() throws Exception {
        givenGame(
                createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, new Snatch(SS3016), new Ward(SCQ077)),
                createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER, new Ward(SSJ011), new Peach(BH3029)),
                createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL));

        mockMvcUtil.playCard(gameId, "player-a", "player-b", SS3016.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        String playPush = drainAndGetPlayerA();
        assertNotNull(findEvent(playPush, "WaitForWardEvent"), "先問無懈");
        assertNull(findEvent(playPush, "AskChooseSnatchCardEvent"), "無懈結算前不能選牌");

        mockMvcUtil.playWardCard(gameId, "player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        drainAndGetPlayerA();
        mockMvcUtil.playWardCard(gameId, "player-a", SCQ077.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        JsonNode ask = findEvent(drainAndGetPlayerA(), "AskChooseSnatchCardEvent");
        assertNotNull(ask, "無懈鏈為偶數 → 生效 → 詢問 A 選牌");
        assertEquals("player-a", ask.get("data").get("playerId").asText());
        assertEquals("player-b", ask.get("data").get("targetPlayerId").asText());
        assertEquals(1, ask.get("data").get("handCardCount").asInt());

        mockMvcUtil.useSnatchEffect(gameId, "player-a", "player-b", null, 0)
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        Player a = saved.getPlayer("player-a");
        assertTrue(a.getHand().getCard(BH3029.getCardId()).isPresent(), "拿到 B 剩下的桃");
        assertTrue(a.getHand().getCard(SSJ011.getCardId()).isEmpty(), "B 打出的無懈不能出現在 A 手上");
        assertEquals(0, saved.getPlayer("player-b").getHandSize());
        assertTrue(saved.getGraveyard().contains(SSJ011.getCardId()));
        assertTrue(saved.isTopBehaviorEmpty());
    }

    @DisplayName("過河拆橋被無懈抵銷 → 不詢問選牌；之後再呼叫 useDismantleEffect → 400，B 的牌都還在")
    @Test
    public void dismantle_cancelledByWard_chooseRejected() throws Exception {
        givenGame(
                createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, new Dismantle(SS3003)),
                createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER, new Ward(SSJ011), new Peach(BH3029)),
                createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL));

        mockMvcUtil.playCard(gameId, "player-a", "player-b", SS3003.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        drainAndGetPlayerA();
        mockMvcUtil.playWardCard(gameId, "player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        assertNull(findEvent(drainAndGetPlayerA(), "AskChooseDismantleCardEvent"));

        mockMvcUtil.useDismantleEffect(gameId, "player-a", "player-b", null, 0)
                .andExpect(status().isBadRequest());

        Game saved = repository.findById(gameId).orElseThrow();
        assertTrue(saved.getPlayer("player-b").getHand().getCard(BH3029.getCardId()).isPresent());
        assertTrue(saved.getGraveyard().contains(SS3003.getCardId()));
        assertTrue(saved.isTopBehaviorEmpty());
    }

    @DisplayName("舊版前端相容：無懈詢問期間就送 useSnatchEffect（index 0 = B 的無懈）→ 暫存跨請求保留 → B 無懈、A 反制後以當下手牌結算 → 拿到桃")
    @Test
    public void snatch_legacyPreselectionSurvivesReload() throws Exception {
        givenGame(
                createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, new Snatch(SS3016), new Ward(SCQ077)),
                createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER, new Ward(SSJ011), new Peach(BH3029)),
                createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL));

        mockMvcUtil.playCard(gameId, "player-a", "player-b", SS3016.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        drainAndGetPlayerA();
        mockMvcUtil.useSnatchEffect(gameId, "player-a", "player-b", null, 0)
                .andExpect(status().isOk());
        drainAndGetPlayerA();
        assertEquals(2, repository.findById(gameId).orElseThrow().getPlayer("player-b").getHandSize(), "無懈結算前不拿");

        mockMvcUtil.playWardCard(gameId, "player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        drainAndGetPlayerA();
        mockMvcUtil.playWardCard(gameId, "player-a", SCQ077.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        String push = drainAndGetPlayerA();
        assertNotNull(findEvent(push, " UseSnatchEvent"), "暫存的選擇在生效時結算");

        Game saved = repository.findById(gameId).orElseThrow();
        assertTrue(saved.getPlayer("player-a").getHand().getCard(BH3029.getCardId()).isPresent());
        assertTrue(saved.getPlayer("player-a").getHand().getCard(SSJ011.getCardId()).isEmpty());
        assertEquals(0, saved.getPlayer("player-b").getHandSize());
        assertTrue(saved.isTopBehaviorEmpty());
    }

    @DisplayName("甘寧奇襲（黑牌當過河拆橋）→ 先問無懈 → C 不出 → 詢問選牌（帶裝備）→ 拆裝備；不存在的裝備 → 400")
    @Test
    public void qiXi_wardFirstThenChooseEquipment() throws Exception {
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        playerB.getEquipment().setWeapon(new QilinBowCard(EH5031));
        givenGame(
                createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH, new Kill(BS8008)),
                playerB,
                createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Ward(SSJ011)));

        mockMvcUtil.useSkillEffect(gameId, "player-a", "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), "player-b")
                .andExpect(status().isOk());
        String skillPush = drainAndGetPlayerA();
        assertNotNull(findEvent(skillPush, "WaitForWardEvent"));
        assertNull(findEvent(skillPush, "AskChooseDismantleCardEvent"));

        mockMvcUtil.playWardCard(gameId, "player-c", "", PlayType.SKIP.getPlayType())
                .andExpect(status().isOk());
        JsonNode ask = findEvent(drainAndGetPlayerA(), "AskChooseDismantleCardEvent");
        assertNotNull(ask);
        assertEquals(EH5031.getCardId(), ask.get("data").get("equipmentCardIds").get(0).asText());

        mockMvcUtil.useDismantleEffect(gameId, "player-a", "player-b", ES2015.getCardId(), null)
                .andExpect(status().isBadRequest());
        mockMvcUtil.useDismantleEffect(gameId, "player-a", "player-b", EH5031.getCardId(), null)
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertFalse(saved.getPlayer("player-b").getEquipment().hasAnyEquipment());
        assertTrue(saved.getGraveyard().contains(EH5031.getCardId()));
        assertTrue(saved.getGraveyard().contains(BS8008.getCardId()));
        assertTrue(saved.isTopBehaviorEmpty());
    }

    /** 主動技 / 主動轉化只能在出牌階段發動；initGame 的 Round 預設停在判定階段。 */
    private static Game inActionPhase(Game game) {
        game.getCurrentRound().setRoundPhase(com.gaas.threeKingdoms.round.RoundPhase.Action);
        return game;
    }
}
