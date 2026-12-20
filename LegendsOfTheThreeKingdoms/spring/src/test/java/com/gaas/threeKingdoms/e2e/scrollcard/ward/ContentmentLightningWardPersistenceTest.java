package com.gaas.threeKingdoms.e2e.scrollcard.ward;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.RoundPhase;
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
 * 判定區同時有樂不思蜀（上，先判）與閃電（下）：樂不思蜀經無懈詢問判定生效後，
 * 閃電又要跨請求詢問無懈 / 瀕死求桃。每個請求之間遊戲都經 MongoDB 存取，
 * 「本回合樂不思蜀已生效」必須持久化（RoundData），否則 A 照樣進出牌階段。
 */
public class ContentmentLightningWardPersistenceTest extends AbstractBaseIntegrationTest {

    private Game givenPlayerAWithContentmentOverLightning(Player playerA, Deck deck) {
        playerA.addDelayScrollCard(new Lightning(SSA014));
        playerA.addDelayScrollCard(new Contentment(SC6071));
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL, new Ward(SSJ011));
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerD);
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.setDeck(deck);
        return game;
    }

    @DisplayName("樂不思蜀（無懈放棄）♦ 生效 → 閃電（無懈放棄）♥ 沒中：經 MongoDB 讀回後 A 仍跳過出牌階段")
    @Test
    public void contentmentSucceedsThenLightningMissesAcrossRequests_actionPhaseSkipped() throws Exception {
        Deck deck = new Deck();
        // Stack：最後一張最先抽 → BD2093 樂不思蜀判定、BH3029 閃電判定、再 2 張 A 摸牌
        deck.add(List.of(new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030), new Peach(BH3029), new Dodge(BD2093)));
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH);
        repository.save(givenPlayerAWithContentmentOverLightning(playerA, deck));

        mockMvcUtil.finishAction(gameId, "player-d").andExpect(status().isOk());
        mockMvcUtil.playWardCard(gameId, "player-c", "", PlayType.SKIP.getPlayType()).andExpect(status().isOk());

        Game mid = repository.findById(gameId).orElseThrow();
        assertTrue(mid.getCurrentRound().isContentmentSucceededThisTurn(), "樂不思蜀生效要存進 MongoDB");
        assertEquals(RoundPhase.Judgement, mid.getCurrentRound().getRoundPhase(), "閃電無懈詢問中");

        mockMvcUtil.playWardCard(gameId, "player-c", "", PlayType.SKIP.getPlayType()).andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(2, saved.getPlayer("player-a").getHandSize(), "A 只有摸牌階段的 2 張");
        assertEquals("player-b", saved.getCurrentRound().getCurrentRoundPlayer().getId(),
                "樂不思蜀生效 → A 的出牌階段被跳過，輪到 B");
        assertFalse(saved.getCurrentRound().isContentmentSucceededThisTurn(), "新回合要重置");
    }

    @DisplayName("甄姬：樂不思蜀生效 → 閃電劈中瀕死 → 自己出桃救回：不重問洛神，仍跳過出牌階段")
    @Test
    public void contentmentSucceedsThenLightningDyingSavedAcrossRequests_actionPhaseSkipped() throws Exception {
        Deck deck = new Deck();
        // Stack：BD2093 樂不思蜀判定（♦ 生效）、SS3003 閃電判定（♠3 劈中）、再 2 張 A 摸牌
        deck.add(List.of(new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030), new Dismantle(SS3003), new Dodge(BD2093)));
        Player playerA = createPlayer("player-a", 3, General.甄姬, HealthStatus.ALIVE, Role.MONARCH,
                new Peach(BH3029));
        repository.save(givenPlayerAWithContentmentOverLightning(playerA, deck));

        mockMvcUtil.finishAction(gameId, "player-d").andExpect(status().isOk());
        mockMvcUtil.useSkillEffect(gameId, "player-a", "洛神", "SKIP", null, null).andExpect(status().isOk());
        mockMvcUtil.playWardCard(gameId, "player-c", "", PlayType.SKIP.getPlayType()).andExpect(status().isOk());
        mockMvcUtil.playWardCard(gameId, "player-c", "", PlayType.SKIP.getPlayType()).andExpect(status().isOk());

        Game dying = repository.findById(gameId).orElseThrow();
        assertEquals(0, dying.getPlayer("player-a").getHP(), "閃電劈中 → 瀕死");

        mockMvcUtil.playCard(gameId, "player-a", "player-a", BH3029.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(1, saved.getPlayer("player-a").getHP());
        assertTrue(saved.getTopBehavior().stream().noneMatch(b -> b.getClass().getSimpleName().contains("Waiting")),
                "救回後不可重問洛神");
        assertEquals(2, saved.getPlayer("player-a").getHandSize(), "救回後照常摸 2 張");
        // 1 HP、手牌 2 張 → 跳過出牌階段後進棄牌階段（不是出牌階段）
        assertEquals("player-a", saved.getCurrentRound().getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Discard, saved.getCurrentRound().getRoundPhase(),
                "樂不思蜀生效 → 救回後跳過出牌階段直接進棄牌");
    }
}
