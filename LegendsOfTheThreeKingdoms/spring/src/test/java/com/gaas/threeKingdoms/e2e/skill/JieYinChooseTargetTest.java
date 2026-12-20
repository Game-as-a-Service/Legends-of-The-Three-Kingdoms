package com.gaas.threeKingdoms.e2e.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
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
 * 結姻（標準版）：targetPlayerId 指定一名已受傷的男性角色，經 HTTP + MongoDB 重建後驗證體力。
 * a = 孫尚香（HP 2、回合主）；b = 甘寧（HP 3）；c = 甄姬（女、HP 1）；d = 甘寧（HP 1，傷較重但沒被選）。
 */
public class JieYinChooseTargetTest extends AbstractBaseIntegrationTest {

    private Game givenGame() {
        Player a = createPlayer("player-a", 3, General.孫尚香, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008), new Peach(BH3029));
        Player b = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player c = createPlayer("player-c", 3, General.甄姬, HealthStatus.ALIVE, Role.REBEL);
        Player d = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        a.getBloodCard().setHp(2);
        b.getBloodCard().setHp(3);
        c.getBloodCard().setHp(1);
        d.getBloodCard().setHp(1);
        return inActionPhase(initGame(gameId, Arrays.asList(a, b, c, d), a));
    }

    @DisplayName("結姻帶 targetPlayerId → 自己與選擇的受傷男性各回 1，從 MongoDB 讀回後體力正確")
    @Test
    public void jieYinHealsChosenWoundedMale() throws Exception {
        repository.save(givenGame());

        mockMvcUtil.useSkillEffect(gameId, "player-a", "結姻", "ACCEPT",
                        List.of(BS8008.getCardId(), BH3029.getCardId()), "player-b")
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(3, saved.getPlayer("player-a").getHP());
        assertEquals(4, saved.getPlayer("player-b").getHP(), "選擇的 b 回 1");
        assertEquals(1, saved.getPlayer("player-d").getHP(), "沒被選的 d 不變");
        assertEquals(0, saved.getPlayer("player-a").getHandSize());
        assertTrue(saved.getCurrentRound().getUsedOncePerTurnSkills().contains("結姻"));
    }

    @DisplayName("結姻選擇女性角色 → 400，MongoDB 中手牌與體力都不變")
    @Test
    public void jieYinFemaleTargetRejected() throws Exception {
        repository.save(givenGame());

        mockMvcUtil.useSkillEffect(gameId, "player-a", "結姻", "ACCEPT",
                        List.of(BS8008.getCardId(), BH3029.getCardId()), "player-c")
                .andExpect(status().isBadRequest());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(2, saved.getPlayer("player-a").getHP());
        assertEquals(1, saved.getPlayer("player-c").getHP());
        assertEquals(2, saved.getPlayer("player-a").getHandSize());
    }

    /** 主動技 / 主動轉化只能在出牌階段發動；initGame 的 Round 預設停在判定階段。 */
    private static Game inActionPhase(Game game) {
        game.getCurrentRound().setRoundPhase(com.gaas.threeKingdoms.round.RoundPhase.Action);
        return game;
    }
}
