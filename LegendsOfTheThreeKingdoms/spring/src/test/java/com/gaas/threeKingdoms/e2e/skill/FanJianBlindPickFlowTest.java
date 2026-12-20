package com.gaas.threeKingdoms.e2e.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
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

/**
 * 標準版反間：目標盲抽周瑜的一張手牌（index），周瑜不能決定給哪張。
 * 發動與目標回應是兩個 HTTP 請求，中間經 MongoDB 重建 WaitingSkillEffectBehavior（#209 教訓）。
 */
public class FanJianBlindPickFlowTest extends AbstractBaseIntegrationTest {

    /** a = 周瑜，手牌 index 0 = 黑桃8 殺、index 1 = 紅心3 桃；b = 甘寧 4 血。 */
    private Game givenZhouYuWithSpadeAndHeart() {
        Player zhouYu = createPlayer("player-a", 3, General.周瑜, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008), new Peach(BH3029));
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = initGame(gameId, Arrays.asList(zhouYu, playerB, playerC, playerD), zhouYu);
        // 主動技只能在出牌階段發動；initGame 的 Round 預設停在判定階段
        game.getCurrentRound().setRoundPhase(com.gaas.threeKingdoms.round.RoundPhase.Action);
        Deck deck = new Deck();
        deck.add(new ArrayList<>(List.of(new Kill(BS9009), new Peach(BH4030), new Peach(BH7033), new Kill(BC0075))));
        game.setDeck(deck);
        return game;
    }

    @DisplayName("周瑜送出黑桃8 id（舊前端）但目標在下一個請求盲抽 index 1 → 拿到紅心3 桃，猜紅心不受傷")
    @Test
    public void targetBlindPicksIndexAcrossRequests() throws Exception {
        repository.save(givenZhouYuWithSpadeAndHeart());

        mockMvcUtil.useSkillEffect(gameId, "player-a", "反間", "ACCEPT", List.of(BS8008.getCardId()), "player-b")
                .andExpect(status().isOk());

        Game waiting = repository.findById(gameId).orElseThrow();
        WaitingSkillEffectBehavior behavior = assertInstanceOf(WaitingSkillEffectBehavior.class, waiting.peekTopBehavior());
        assertEquals("反間", behavior.getSkillName());
        assertEquals("player-a", behavior.getParam("FANJIAN_ZHOUYU_ID"), "周瑜 id 要從 MongoDB 讀回");
        assertEquals("player-b", waiting.getCurrentRound().getActivePlayer().getId());

        mockMvcUtil.useSkillEffect(gameId, "player-b", "反間", "HEART", List.of("1"), null)
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(4, saved.getPlayer("player-b").getHP(), "抽到紅心、猜紅心 → 不受傷");
        assertTrue(saved.getPlayer("player-b").getHand().getCard(BH3029.getCardId()).isPresent());
        assertTrue(saved.getPlayer("player-a").getHand().getCard(BS8008.getCardId()).isPresent(),
                "周瑜指定的黑桃8 不會被給出");
        assertTrue(saved.isTopBehaviorEmpty());
        assertEquals("player-a", saved.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("目標盲抽 index 0（黑桃8）猜紅心 → 受 1 傷")
    @Test
    public void targetBlindPicksSpadeWrongGuess() throws Exception {
        repository.save(givenZhouYuWithSpadeAndHeart());

        mockMvcUtil.useSkillEffect(gameId, "player-a", "反間", "ACCEPT", List.of(), "player-b")
                .andExpect(status().isOk());
        mockMvcUtil.useSkillEffect(gameId, "player-b", "反間", "HEART", List.of("0"), null)
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(3, saved.getPlayer("player-b").getHP());
        assertTrue(saved.getPlayer("player-b").getHand().getCard(BS8008.getCardId()).isPresent());
        assertTrue(saved.getPlayer("player-a").getHand().getCard(BH3029.getCardId()).isPresent());
    }
}
