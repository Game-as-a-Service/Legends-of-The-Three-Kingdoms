package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.BH3029;
import static com.gaas.threeKingdoms.handcard.PlayCard.BS8008;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 標準版反間：目標選花色後「盲抽」周瑜的一張手牌，周瑜不能決定給哪張。
 * 原本由周瑜的 cardIds[0] 指定給出的牌 → 周瑜永遠能給一張花色不符的牌。
 */
public class FanJianBlindPickTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    /** 周瑜手牌：index 0 = 黑桃8 殺、index 1 = 紅心3 桃；目標 = 甘寧 player-b。 */
    private Game givenZhouYuWithSpadeAndHeart() {
        Game game = createGame(General.周瑜, General.甘寧, General.甘寧, General.甘寧);
        Player zhouYu = game.getPlayer("player-a");
        zhouYu.getHand().addCardToHand(new Kill(BS8008));
        zhouYu.getHand().addCardToHand(new Peach(BH3029));
        return game;
    }

    @DisplayName("周瑜指定黑桃8，但目標抽 index 1（紅心3 桃）並猜紅心 → 拿到紅心3，不受傷；周瑜留下黑桃8")
    @Test
    public void targetPicksByIndex_zhouYuCardIdIgnored() {
        Game game = givenZhouYuWithSpadeAndHeart();
        Player zhouYu = game.getPlayer("player-a");
        Player target = game.getPlayer("player-b");
        int hp = target.getHP();

        game.playerUseSkillEffect("player-a", "反間", "ACCEPT", List.of(BS8008.getCardId()), "player-b");
        List<DomainEvent> events = game.playerUseSkillEffect("player-b", "反間", "HEART", List.of("1"), null);

        assertEquals(hp, target.getHP(), "抽到紅心、猜紅心 → 不受傷");
        assertTrue(target.getHand().getCard(BH3029.getCardId()).isPresent());
        assertTrue(zhouYu.getHand().getCard(BS8008.getCardId()).isPresent(), "周瑜指定的牌不會被給出");
        assertFalse(zhouYu.getHand().getCard(BH3029.getCardId()).isPresent());
        SkillEffectEvent result = events.stream().filter(e -> e instanceof SkillEffectEvent)
                .map(e -> (SkillEffectEvent) e).findFirst().orElseThrow();
        assertEquals(List.of(BH3029.getCardId()), result.getDataCardIds(), "抽到的牌要展示在事件上");
        assertEquals("反間：甘寧 選擇紅心，獲得 周瑜 的一張手牌 → 猜中花色，不受傷", result.getMessage());
    }

    @DisplayName("周瑜發動時不必帶牌：目標抽 index 0（黑桃8）猜紅心 → 受 1 傷")
    @Test
    public void activateWithoutCard_targetPicksIndexZero() {
        Game game = givenZhouYuWithSpadeAndHeart();
        Player target = game.getPlayer("player-b");
        int hp = target.getHP();

        game.playerUseSkillEffect("player-a", "反間", "ACCEPT", List.of(), "player-b");
        game.playerUseSkillEffect("player-b", "反間", "HEART", List.of("0"), null);

        assertEquals(hp - 1, target.getHP());
        assertTrue(target.getHand().getCard(BS8008.getCardId()).isPresent());
    }

    @DisplayName("目標沒帶 index → 伺服器隨機抽一張周瑜手牌（兩張其中之一）")
    @Test
    public void noIndex_serverPicksRandomCard() {
        Game game = givenZhouYuWithSpadeAndHeart();
        Player zhouYu = game.getPlayer("player-a");
        Player target = game.getPlayer("player-b");

        game.playerUseSkillEffect("player-a", "反間", "ACCEPT", null, "player-b");
        game.playerUseSkillEffect("player-b", "反間", "SPADE", null, null);

        assertEquals(1, zhouYu.getHandSize());
        assertEquals(1, target.getHandSize());
    }

    @DisplayName("index 超出周瑜手牌數或非數字 → 拒絕，仍在等待目標回應")
    @Test
    public void invalidIndexRejected() {
        Game game = givenZhouYuWithSpadeAndHeart();
        game.playerUseSkillEffect("player-a", "反間", "ACCEPT", null, "player-b");

        assertThrows(IllegalArgumentException.class,
                () -> game.playerUseSkillEffect("player-b", "反間", "HEART", List.of("2"), null));
        assertThrows(IllegalArgumentException.class,
                () -> game.playerUseSkillEffect("player-b", "反間", "HEART", List.of(BS8008.getCardId()), null));
        assertEquals(2, game.getPlayer("player-a").getHandSize());
    }

    @DisplayName("周瑜沒有手牌 → 不能發動反間")
    @Test
    public void noHandCard_cannotActivate() {
        Game game = createGame(General.周瑜, General.甘寧, General.甘寧, General.甘寧);
        assertThrows(IllegalArgumentException.class,
                () -> game.playerUseSkillEffect("player-a", "反間", "ACCEPT", null, "player-b"));
    }
}
