package com.gaas.threeKingdoms.Ward;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Stack;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 判定區同時有樂不思蜀與閃電：樂不思蜀判定生效後，閃電後續的判定（無懈詢問 / 瀕死被桃救回）
 * 都不能讓「跳過出牌階段」的結果遺失；救回後也不可重問洛神等準備階段技能。
 * Deck 為 Stack：list 最後一個元素最先被抽。
 */
public class ContentmentWithLightningSkipActionTest {

    private static boolean contentmentSucceeded(List<DomainEvent> events) {
        return events.stream().filter(ContentmentEvent.class::isInstance)
                .map(ContentmentEvent.class::cast).anyMatch(ContentmentEvent::isSuccess);
    }

    private static boolean hasLuoShenAsk(List<DomainEvent> events) {
        return events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent ask
                && "洛神".equals(ask.getSkillName()));
    }

    @DisplayName("""
            Given A(甘寧) 判定區：閃電（下）+ 樂不思蜀（上，先判定），C 有無懈可擊
            When 樂不思蜀無懈詢問 C 放棄 → 判定 ♦ 生效；閃電無懈詢問 C 放棄 → 判定 ♥ 沒中
            Then A 摸牌後直接跳過出牌階段（回合交給 B）
            """)
    @Test
    public void contentmentSucceedsViaWardPrompt_thenLightningMisses_actionPhaseSkipped() {
        Game game = new Game();
        Deck deck = new Deck();
        deck.add(List.of(
                new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), // spare
                new Peach(BH4030), new Peach(BH4030),   // A 摸牌 2 張
                new Peach(BH3029),                      // 閃電判定：♥ 沒中
                new Dodge(BD2093)                       // 樂不思蜀判定：♦ 生效
        ));
        game.setDeck(deck);

        Player playerA = createPlayer("player-a", 4, General.甘寧, Role.MONARCH);
        playerA.addDelayScrollCard(new Lightning(SSA014));
        playerA.addDelayScrollCard(new Contentment(SC6071));
        Player playerB = createPlayer("player-b", 4, General.甘寧, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, Role.REBEL);
        playerC.getHand().addCardToHand(List.of(new Ward(SSJ011)));
        Player playerD = createPlayer("player-d", 4, General.甘寧, Role.TRAITOR);
        setUp(game, playerA, playerB, playerC, playerD);

        game.finishAction(playerD.getId());
        List<DomainEvent> contentmentEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
        assertTrue(contentmentSucceeded(contentmentEvents), "樂不思蜀判定 ♦ 應生效");
        assertTrue(contentmentEvents.stream().anyMatch(WaitForWardEvent.class::isInstance), "接著詢問閃電的無懈");

        List<DomainEvent> lightningEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());

        LightningEvent lightningEvent = lightningEvents.stream().filter(LightningEvent.class::isInstance)
                .map(LightningEvent.class::cast).findFirst().orElseThrow();
        assertFalse(lightningEvent.isSuccess());
        assertTrue(lightningEvents.stream().anyMatch(DrawCardEvent.class::isInstance), "A 仍要摸牌");
        assertEquals(2, playerA.getHandSize());
        assertNotEquals("player-a", game.getCurrentRound().getCurrentRoundPlayer().getId(),
                "樂不思蜀生效 → A 的出牌階段應被跳過");
    }

    @DisplayName("""
            Given A(甘寧) 判定區：樂不思蜀（下）+ 閃電（上，先判定），C 有無懈可擊
            When 閃電無懈詢問 C 放棄 → ♥ 沒中；樂不思蜀無懈詢問 C 放棄 → ♦ 生效
            Then A 摸牌後跳過出牌階段（順序互換也一樣）
            """)
    @Test
    public void lightningJudgedFirst_thenContentmentSucceeds_actionPhaseSkipped() {
        Game game = new Game();
        Deck deck = new Deck();
        deck.add(List.of(
                new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030),   // A 摸牌 2 張
                new Dodge(BD2093),                      // 樂不思蜀判定：♦ 生效
                new Peach(BH3029)                       // 閃電判定：♥ 沒中
        ));
        game.setDeck(deck);

        Player playerA = createPlayer("player-a", 4, General.甘寧, Role.MONARCH);
        playerA.addDelayScrollCard(new Contentment(SC6071));
        playerA.addDelayScrollCard(new Lightning(SSA014));
        Player playerB = createPlayer("player-b", 4, General.甘寧, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, Role.REBEL);
        playerC.getHand().addCardToHand(List.of(new Ward(SSJ011)));
        Player playerD = createPlayer("player-d", 4, General.甘寧, Role.TRAITOR);
        setUp(game, playerA, playerB, playerC, playerD);

        game.finishAction(playerD.getId());
        game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
        List<DomainEvent> events = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());

        assertTrue(contentmentSucceeded(events));
        assertEquals(2, playerA.getHandSize());
        assertNotEquals("player-a", game.getCurrentRound().getCurrentRoundPlayer().getId(),
                "樂不思蜀生效 → A 的出牌階段應被跳過");
    }

    @DisplayName("""
            Given A(甄姬, 3HP, 手上一張桃) 判定區：閃電（下）+ 樂不思蜀（上），C 有無懈可擊
            When 洛神放棄 → 樂不思蜀（無懈放棄）♦ 生效 → 閃電（無懈放棄）♠3 劈中 → 瀕死 → A 自己出桃救回
            Then 不重問洛神；A 摸牌後跳過出牌階段
            """)
    @Test
    public void contentmentSucceeds_lightningHitsDying_savedByPeach_actionStillSkipped_luoShenNotReAsked() {
        Game game = new Game();
        Deck deck = new Deck();
        deck.add(List.of(
                new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030),   // A 摸牌 2 張
                new Dismantle(SS3003),                  // 閃電判定：♠3 劈中
                new Dodge(BD2093)                       // 樂不思蜀判定：♦ 生效
        ));
        game.setDeck(deck);

        Player playerA = createPlayer("player-a", 3, General.甄姬, Role.MONARCH);
        playerA.getHand().addCardToHand(List.of(new Peach(BH3029)));
        playerA.addDelayScrollCard(new Lightning(SSA014));
        playerA.addDelayScrollCard(new Contentment(SC6071));
        Player playerB = createPlayer("player-b", 4, General.甘寧, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, Role.REBEL);
        playerC.getHand().addCardToHand(List.of(new Ward(SSJ011)));
        Player playerD = createPlayer("player-d", 4, General.甘寧, Role.TRAITOR);
        setUp(game, playerA, playerB, playerC, playerD);

        assertTrue(hasLuoShenAsk(game.finishAction(playerD.getId())), "準備階段先問洛神");
        game.playerUseSkillEffect("player-a", "洛神", "SKIP", null, null);
        List<DomainEvent> contentmentEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
        assertTrue(contentmentSucceeded(contentmentEvents));
        List<DomainEvent> lightningEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
        assertTrue(lightningEvents.stream().anyMatch(AskPeachEvent.class::isInstance), "閃電劈中 → 瀕死求桃");
        assertEquals(0, playerA.getHP());

        List<DomainEvent> peachEvents = game.playerPlayCard("player-a", BH3029.getCardId(), "player-a",
                PlayType.ACTIVE.getPlayType());

        assertEquals(1, playerA.getHP());
        assertFalse(hasLuoShenAsk(peachEvents), "洛神只在準備階段問一次，救回後不可重問");
        assertTrue(peachEvents.stream().anyMatch(DrawCardEvent.class::isInstance), "救回後繼續摸牌");
        assertNotEquals(RoundPhase.Action, game.getCurrentRound().getRoundPhase(),
                "樂不思蜀生效 → 救回後仍要跳過出牌階段");
        assertFalse("player-a".equals(game.getCurrentRound().getCurrentRoundPlayer().getId())
                        && game.getCurrentRound().getRoundPhase() == RoundPhase.Action);
    }

    @DisplayName("""
            Given A(甄姬, 3HP, 手上一張桃) 判定區：閃電（下）+ 樂不思蜀（上），場上無人有無懈
            When 洛神放棄 → 樂不思蜀 ♦ 生效 → 閃電 ♠3 劈中 → 瀕死 → A 出桃救回
            Then 不重問洛神；A 摸牌後跳過出牌階段
            """)
    @Test
    public void noWard_contentmentSucceeds_lightningHitsDying_saved_actionStillSkipped_luoShenNotReAsked() {
        Game game = new Game();
        Deck deck = new Deck();
        deck.add(List.of(
                new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030),   // A 摸牌 2 張
                new Dismantle(SS3003),                  // 閃電判定：♠3 劈中
                new Dodge(BD2093)                       // 樂不思蜀判定：♦ 生效
        ));
        game.setDeck(deck);

        Player playerA = createPlayer("player-a", 3, General.甄姬, Role.MONARCH);
        playerA.getHand().addCardToHand(List.of(new Peach(BH3029)));
        playerA.addDelayScrollCard(new Lightning(SSA014));
        playerA.addDelayScrollCard(new Contentment(SC6071));
        Player playerB = createPlayer("player-b", 4, General.甘寧, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, Role.TRAITOR);
        setUp(game, playerA, playerB, playerC, playerD);

        game.finishAction(playerD.getId());
        List<DomainEvent> judgeEvents = game.playerUseSkillEffect("player-a", "洛神", "SKIP", null, null);
        assertTrue(contentmentSucceeded(judgeEvents));
        assertTrue(judgeEvents.stream().anyMatch(AskPeachEvent.class::isInstance));

        List<DomainEvent> peachEvents = game.playerPlayCard("player-a", BH3029.getCardId(), "player-a",
                PlayType.ACTIVE.getPlayType());

        assertEquals(1, playerA.getHP());
        assertFalse(hasLuoShenAsk(peachEvents), "洛神只在準備階段問一次，救回後不可重問");
        assertTrue(peachEvents.stream().anyMatch(DrawCardEvent.class::isInstance), "救回後繼續摸牌");
        assertNotEquals(RoundPhase.Action, game.getCurrentRound().getRoundPhase(),
                "樂不思蜀生效 → 救回後仍要跳過出牌階段");
    }

    @DisplayName("""
            Given A(甘寧) 判定區：閃電（下）+ 樂不思蜀（上），B 為司馬懿（有手牌），場上無無懈
            When 樂不思蜀判定暫停問鬼才 → SKIP（♦ 生效）；閃電判定暫停問鬼才 → SKIP（♥ 沒中）
            Then A 摸牌後跳過出牌階段
            """)
    @Test
    public void contentmentSucceedsViaGuiCaiPrompt_thenLightningMisses_actionPhaseSkipped() {
        Game game = new Game();
        Deck deck = new Deck();
        deck.add(List.of(
                new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030),   // A 摸牌 2 張
                new Peach(BH3029),                      // 閃電判定：♥ 沒中
                new Dodge(BD2093)                       // 樂不思蜀判定：♦ 生效
        ));
        game.setDeck(deck);

        Player playerA = createPlayer("player-a", 4, General.甘寧, Role.MONARCH);
        playerA.addDelayScrollCard(new Lightning(SSA014));
        playerA.addDelayScrollCard(new Contentment(SC6071));
        Player playerB = createPlayer("player-b", 3, General.司馬懿, Role.MINISTER);
        playerB.getHand().addCardToHand(List.of(new Dodge(BD3094)));
        Player playerC = createPlayer("player-c", 4, General.甘寧, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, Role.TRAITOR);
        setUp(game, playerA, playerB, playerC, playerD);

        game.finishAction(playerD.getId());
        List<DomainEvent> contentmentEvents = game.playerUseSkillEffect("player-b", "鬼才", "SKIP", null, null);
        assertTrue(contentmentSucceeded(contentmentEvents));
        List<DomainEvent> lightningEvents = game.playerUseSkillEffect("player-b", "鬼才", "SKIP", null, null);

        assertTrue(lightningEvents.stream().anyMatch(LightningTransferredEvent.class::isInstance));
        assertEquals(2, playerA.getHandSize());
        assertNotEquals("player-a", game.getCurrentRound().getCurrentRoundPlayer().getId(),
                "樂不思蜀生效 → A 的出牌階段應被跳過");
    }

    @DisplayName("""
            Given A(甘寧) 判定區：閃電（下）+ 樂不思蜀（上），C 有無懈可擊
            When 樂不思蜀判定 ♥ 失效；閃電判定 ♥ 沒中
            Then A 正常進入出牌階段（對照組）
            """)
    @Test
    public void control_contentmentFailsHeart_lightningMisses_actionPhaseHappens() {
        Game game = new Game();
        Deck deck = new Deck();
        deck.add(List.of(
                new Peach(BH4030), new Peach(BH4030), new Peach(BH4030), new Peach(BH4030),
                new Peach(BH4030), new Peach(BH4030),   // A 摸牌 2 張
                new Peach(BH3029),                      // 閃電判定：♥ 沒中
                new Peach(BH3029)                       // 樂不思蜀判定：♥ 失效
        ));
        game.setDeck(deck);

        Player playerA = createPlayer("player-a", 4, General.甘寧, Role.MONARCH);
        playerA.addDelayScrollCard(new Lightning(SSA014));
        playerA.addDelayScrollCard(new Contentment(SC6071));
        Player playerB = createPlayer("player-b", 4, General.甘寧, Role.MINISTER);
        Player playerC = createPlayer("player-c", 4, General.甘寧, Role.REBEL);
        playerC.getHand().addCardToHand(List.of(new Ward(SSJ011)));
        Player playerD = createPlayer("player-d", 4, General.甘寧, Role.TRAITOR);
        setUp(game, playerA, playerB, playerC, playerD);

        game.finishAction(playerD.getId());
        List<DomainEvent> contentmentEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
        assertFalse(contentmentSucceeded(contentmentEvents));
        game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());

        assertEquals("player-a", game.getCurrentRound().getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRound().getRoundPhase());
        assertEquals(2, playerA.getHandSize());
    }

    private void setUp(Game game, Player... players) {
        game.setPlayers(new ArrayList<>(Arrays.asList(players)));
        game.setCurrentRound(new Round(players[3]));
        game.enterPhase(new Normal(game));
    }

    private Player createPlayer(String id, int hp, General general, Role role) {
        return PlayerBuilder.construct()
                .withId(id)
                .withBloodCard(new BloodCard(hp))
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withGeneralCard(new GeneralCard(general))
                .withRoleCard(new RoleCard(role))
                .withHealthStatus(HealthStatus.ALIVE)
                .withDelayScrollCards(new Stack<>())
                .build();
    }
}
