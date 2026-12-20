package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.behavior.behavior.NormalActiveKillBehavior;
import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Stack;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;

public class DiscardCardTest {

    @DisplayName("""
            Given
            A 玩家棄牌階段
            A 玩家手牌爲 殺x4 閃x1
            A 玩家血量hp 為 4
                    
            When
            A 玩家棄閃x1
                    
            Then
            A 玩家手牌有殺x4
            RoundPhase 是 Action
            currentRoundPlayer 是 B 玩家
            """)
    @Test
    public void givenAPlayerWithKillAndDodge_WhenDiscardCard_ThenAPlayerOnlyWithKill() {
        //Given
        var game = new Game();
        game.initDeck();

        Player playerA = PlayerBuilder
                .construct()
                .withId("player-a")
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(General.劉備))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.MONARCH))
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withDelayScrollCards(new Stack<>())
                .build();

        Player playerB = PlayerBuilder
                .construct()
                .withId("player-b")
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(General.司馬懿))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.MONARCH))
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withDelayScrollCards(new Stack<>())
                .build();

        Player playerC = PlayerBuilder
                .construct()
                .withId("player-C")
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(General.司馬懿))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.MONARCH))
                .withEquipment(new Equipment())
                .withHand(new Hand())
                .withDelayScrollCards(new Stack<>())
                .build();

        Player playerD = PlayerBuilder
                .construct()
                .withId("player-D")
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(General.司馬懿))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.MONARCH))
                .withEquipment(new Equipment())
                .withHand(new Hand())
                .withDelayScrollCards(new Stack<>())
                .build();

        List<Player> players = asList(
                playerA,
                playerB,
                playerC,
                playerD);

        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS9009), new Kill(BH0036), new Kill(BC4056), new Dodge(BHK039)));

        game.setPlayers(players);
        Round currentRound = new Round(playerA);
        currentRound.setRoundPhase(RoundPhase.Discard);
        game.setCurrentRound(currentRound);
        game.enterPhase(new Normal(game));;

        //When
        game.playerDiscardCard("player-a", asList("BHK039"));

        //Then
        Assertions.assertEquals(Arrays.asList(new Kill(BS8008), new Kill(BS9009), new Kill(BH0036), new Kill(BC4056)), game.getPlayer("player-a").getHand().getCards());
        Assertions.assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        Assertions.assertEquals("player-b", game.getCurrentRoundPlayer().getId());

    }


    // ===== 棄牌防呆（非棄牌階段 / 非回合玩家 / 結算中 / 張數不符 / 非自己手牌）=====

    /** A 劉備 HP 4，手牌 殺x4 + 閃x1（需棄 1）；其他玩家皆為無關的甘寧。 */
    private Game givenPlayerAHasFiveCardsAndHpFour(RoundPhase phase) {
        Game game = new Game();
        game.initDeck();
        Player playerA = buildPlayer("player-a", General.劉備, Role.MONARCH);
        List<Player> players = asList(
                playerA,
                buildPlayer("player-b", General.甘寧, Role.REBEL),
                buildPlayer("player-c", General.甘寧, Role.REBEL),
                buildPlayer("player-d", General.甘寧, Role.TRAITOR));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BS9009), new Kill(BH0036), new Kill(BC4056), new Dodge(BHK039)));
        players.get(1).getHand().addCardToHand(new Kill(BS0010));
        game.setPlayers(players);
        Round currentRound = new Round(playerA);
        currentRound.setRoundPhase(phase);
        game.setCurrentRound(currentRound);
        game.enterPhase(new Normal(game));
        return game;
    }

    private Player buildPlayer(String id, General general, Role role) {
        return PlayerBuilder.construct()
                .withId(id)
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(general))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(role))
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withDelayScrollCards(new Stack<>())
                .build();
    }

    private void assertRejectedWithoutSideEffect(Game game, Class<? extends RuntimeException> expected, String playerId, List<String> cardIds) {
        RoundPhase phaseBefore = game.getCurrentRoundPhase();
        List<String> handBefore = game.getPlayer("player-a").getHand().getAllCardIds();
        List<String> otherHandBefore = game.getPlayer("player-b").getHand().getAllCardIds();
        int graveyardBefore = game.getGraveyard().getGraveYardDeck().size();

        Assertions.assertThrows(expected, () -> game.playerDiscardCard(playerId, cardIds));

        Assertions.assertEquals("player-a", game.getCurrentRoundPlayer().getId(), "回合不可前進");
        Assertions.assertEquals(phaseBefore, game.getCurrentRoundPhase(), "階段不可改變");
        Assertions.assertEquals(handBefore, game.getPlayer("player-a").getHand().getAllCardIds(), "A 手牌不可變");
        Assertions.assertEquals(otherHandBefore, game.getPlayer("player-b").getHand().getAllCardIds(), "B 手牌不可變");
        Assertions.assertEquals(graveyardBefore, game.getGraveyard().getGraveYardDeck().size(), "棄牌堆不可變");
    }

    @DisplayName("出牌階段送空陣列棄牌 → 拒絕，回合不會結束")
    @Test
    public void discardEmptyListDuringActionPhase_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Action);
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-a", List.of());
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, null, List.of());
    }

    @DisplayName("出牌階段送足夠張數棄牌 → 仍拒絕")
    @Test
    public void discardDuringActionPhase_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Action);
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-a", List.of("BHK039"));
    }

    @DisplayName("非回合玩家棄牌 → 拒絕")
    @Test
    public void discardByNonCurrentPlayer_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-b", List.of("BHK039"));
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-b", List.of("BS0010"));
    }

    @DisplayName("尚有結算進行中（topBehavior 非空）時棄牌 → 拒絕")
    @Test
    public void discardWhileBehaviorStackNotEmpty_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        Player a = game.getPlayer("player-a");
        game.updateTopBehavior(new NormalActiveKillBehavior(game, a, List.of("player-b"), game.getPlayer("player-b"),
                BS8008.getCardId(), "active", new Kill(BS8008)));
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-a", List.of("BHK039"));
    }

    @DisplayName("棄牌張數少於需棄張數 → 拒絕")
    @Test
    public void discardFewerThanRequired_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        assertRejectedWithoutSideEffect(game, IllegalArgumentException.class, "player-a", List.of());
    }

    @DisplayName("棄牌張數多於需棄張數 → 拒絕")
    @Test
    public void discardMoreThanRequired_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        assertRejectedWithoutSideEffect(game, IllegalArgumentException.class, "player-a", List.of("BHK039", "BS8008"));
    }

    @DisplayName("不需要棄牌（手牌未超過上限）時棄牌 → 拒絕")
    @Test
    public void discardWhenNothingToDiscard_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        game.getPlayer("player-a").getHand().playCard("BHK039"); // 手牌 4 = HP 4
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-a", List.of());
        assertRejectedWithoutSideEffect(game, IllegalStateException.class, "player-a", List.of("BS8008"));
    }

    @DisplayName("棄別人的手牌 / 不存在的牌 → 拒絕（不再 500）")
    @Test
    public void discardCardNotInOwnHand_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        assertRejectedWithoutSideEffect(game, IllegalArgumentException.class, "player-a", List.of("BS0010"));
        assertRejectedWithoutSideEffect(game, IllegalArgumentException.class, "player-a", List.of("NOT_A_CARD"));
    }

    @DisplayName("同一張牌重複棄 → 拒絕")
    @Test
    public void discardDuplicateCardIds_isRejected() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Dodge(BH2028)); // 手牌 6，需棄 2
        assertRejectedWithoutSideEffect(game, IllegalArgumentException.class, "player-a", List.of("BHK039", "BHK039"));
    }

    @DisplayName("棄牌階段、回合玩家、剛好棄需棄張數 → 成功，換下一位玩家；未帶 playerId（舊前端）也可")
    @Test
    public void discardExactlyRequired_succeeds() {
        Game game = givenPlayerAHasFiveCardsAndHpFour(RoundPhase.Discard);
        game.playerDiscardCard(null, List.of("BHK039"));

        Assertions.assertEquals(Arrays.asList(new Kill(BS8008), new Kill(BS9009), new Kill(BH0036), new Kill(BC4056)), game.getPlayer("player-a").getHand().getCards());
        Assertions.assertEquals("player-b", game.getCurrentRoundPlayer().getId());
        Assertions.assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        Assertions.assertTrue(game.getGraveyard().getGraveYardDeck().stream().anyMatch(c -> c.getId().equals("BHK039")));
    }

}
