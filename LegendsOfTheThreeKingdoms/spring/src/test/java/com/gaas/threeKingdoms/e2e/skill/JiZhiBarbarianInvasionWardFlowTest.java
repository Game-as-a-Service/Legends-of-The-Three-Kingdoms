package com.gaas.threeKingdoms.e2e.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.Stage;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 使用者回報：黃月英出南蠻入侵，集智摸到無懈可擊，應能立即用在這張南蠻上替隊友擋（跨請求，經 MongoDB reload）。
 * 集智在「使用」時摸牌（結算／無懈詢問之前）；南蠻逐人結算的無懈窗包含出牌者。
 */
public class JiZhiBarbarianInvasionWardFlowTest extends AbstractBaseIntegrationTest {

    private static final String ACTIVE = PlayType.ACTIVE.getPlayType();

    @Test
    public void huangYueYingWardsOwnBarbarianInvasionForTeammate_withJiZhiDrawnWard() throws Exception {
        Player playerA = createPlayer("player-a", 3, General.黃月英, HealthStatus.ALIVE, Role.MONARCH,
                new BarbarianInvasion(SS7007));
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        // 集智摸到無懈（SSJ011）；出無懈時集智再摸到殺（BS8008）
        game.getDeck().putBackOnTop(List.of(new Ward(SSJ011), new Kill(BS8008)));
        repository.save(game);

        mockMvcUtil.playCard(gameId, "player-a", "", SS7007.getCardId(), ACTIVE)
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertTrue(saved.getPlayer("player-a").getHand().getCards().stream()
                .anyMatch(c -> c.getId().equals(SSJ011.getCardId())), "集智摸到無懈");
        assertEquals(Stage.Wait_Accept_Ward_Effect, saved.getCurrentRound().getStage(),
                "對 B 的逐人結算開無懈窗（A 持無懈）");
        assertEquals(List.of("player-a"), saved.getTopBehavior().peek().getReactionPlayers());

        String toA = websocketUtil.getValue("player-a");
        assertNotNull(toA);
        assertTrue(toA.contains("\"AskPlayWardEvent\""), "黃月英應被詢問是否出無懈：" + toA);
        int jiZhiIdx = toA.indexOf("發動集智");
        int drawIdx = toA.indexOf("\"DrawCardEvent\"");
        int askWardIdx = toA.indexOf("\"AskPlayWardEvent\"");
        assertTrue(jiZhiIdx >= 0 && jiZhiIdx < drawIdx && drawIdx < askWardIdx,
                "集智公告 → 摸牌 → 無懈詢問");
        String toB = websocketUtil.getValue("player-b");
        assertNotNull(toB);
        assertTrue(toB.contains("\"WaitForWardEvent\""));
        assertFalse(toB.contains("\"AskPlayWardEvent\""));

        // A 出無懈（另一個請求，WardBehavior 經 reload）→ 南蠻對 B 無效，輪到 C
        mockMvcUtil.playWardCard(gameId, "player-a", SSJ011.getCardId(), ACTIVE)
                .andExpect(status().isOk());

        saved = repository.findById(gameId).orElseThrow();
        assertEquals(4, saved.getPlayer("player-b").getHP(), "B 被無懈保護");
        assertEquals("player-c", saved.getCurrentRound().getActivePlayer().getId());
        assertEquals(Stage.Normal, saved.getCurrentRound().getStage());
        Player a = saved.getPlayer("player-a");
        assertEquals(1, a.getHandSize(), "出無懈後集智再摸殺");
        assertTrue(a.getHand().getCards().stream().anyMatch(c -> c.getId().equals(BS8008.getCardId())));

        String toC = websocketUtil.getValue("player-c");
        toC = websocketUtil.getValue("player-c");
        assertNotNull(toC);
        assertTrue(toC.contains("\"AskKillEvent\""), "C 被要求出殺：" + toC);
    }
}
