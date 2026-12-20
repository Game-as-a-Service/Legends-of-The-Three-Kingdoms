package com.gaas.threeKingdoms.e2e.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.EquipmentPlayType;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 郭嘉 天妒 × 八卦陣：A 殺 B（郭嘉，穿八卦陣），八卦陣判定牌生效後由天妒收入 B 手牌。
 * 鬼才路徑跨 request（暫停 → MongoDB reload → resume），收的是替換後的最終判定牌。
 */
public class TianDuEightDiagramTest extends AbstractBaseIntegrationTest {

    private void givenAKillsGuoJiaWithEightDiagram(General generalC, HandCard judgementCard,
                                                   HandCard... cardsC) throws Exception {
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008));
        Player playerB = createPlayer("player-b", 4, General.郭嘉, HealthStatus.ALIVE, Role.MINISTER);
        playerB.getEquipment().setArmor(new EightDiagramTactic(EC2067));
        Player playerC = createPlayer("player-c", 4, generalC, HealthStatus.ALIVE, Role.REBEL, cardsC);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        Deck deck = new Deck();
        deck.add(List.of(judgementCard));
        game.setDeck(deck);
        repository.save(game);

        mockMvcUtil.playCard(gameId, "player-a", "player-b", "BS8008", PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        mockMvcUtil.useEquipment(gameId, "player-b", "player-b", "EC2067", EquipmentPlayType.ACTIVE)
                .andExpect(status().isOk());
    }

    private boolean inHand(Game game, String playerId, String cardId) {
        return game.getPlayer(playerId).getHand().getCards().stream()
                .anyMatch(c -> c.getId().equals(cardId));
    }

    @Test
    public void redJudgement_dodged_andTianDuTakesJudgementCard() throws Exception {
        givenAKillsGuoJiaWithEightDiagram(General.甘寧, new Peach(BH3029));

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(4, saved.getPlayer("player-b").getHP(), "八卦陣成功視為出閃");
        assertTrue(inHand(saved, "player-b", "BH3029"), "天妒：判定牌入手");
        assertTrue(saved.getTopBehavior().isEmpty(), "殺已結算");
    }

    @Test
    public void blackJudgement_tianDuTakesCard_thenAskedForDodge() throws Exception {
        givenAKillsGuoJiaWithEightDiagram(General.甘寧, new Kill(BS9009));

        Game afterJudgement = repository.findById(gameId).orElseThrow();
        assertTrue(inHand(afterJudgement, "player-b", "BS9009"), "天妒：判定牌入手");
        assertFalse(afterJudgement.getTopBehavior().isEmpty(), "等 B 回應出閃");
        assertEquals("player-b", afterJudgement.getCurrentRound().getActivePlayer().getId());

        mockMvcUtil.playCard(gameId, "player-b", "player-a", "", "skip")
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(3, saved.getPlayer("player-b").getHP());
        assertTrue(inHand(saved, "player-b", "BS9009"), "受傷後天妒收的牌仍在手（郭嘉受傷接著會問遺計）");
    }

    @Test
    public void guiCaiReplacesJudgement_tianDuTakesFinalCard() throws Exception {
        givenAKillsGuoJiaWithEightDiagram(General.司馬懿, new Kill(BS9009), new Peach(BH3029));

        Game paused = repository.findById(gameId).orElseThrow();
        assertEquals("player-c", paused.getCurrentRound().getActivePlayer().getId(), "鬼才詢問中");
        assertFalse(inHand(paused, "player-b", "BS9009"), "判定未生效前不收");

        mockMvc.perform(post("/api/games/" + gameId + "/player:useSkillEffect")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"playerId\": \"player-c\", \"skillName\": \"鬼才\", \"choice\": \"ACCEPT\", \"cardIds\": [\"BH3029\"] }"))
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(4, saved.getPlayer("player-b").getHP(), "紅心替換 → 八卦陣成功");
        assertTrue(inHand(saved, "player-b", "BH3029"), "天妒收替換後的最終判定牌");
        assertFalse(inHand(saved, "player-b", "BS9009"), "原判定牌不收");
        assertTrue(saved.getTopBehavior().isEmpty());
        assertEquals("player-a", saved.getCurrentRound().getActivePlayer().getId());
    }
}
