package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.behavior.behavior.BountifulHarvestBehavior;
import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.BountifulHarvest;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 五穀豐登卡牌守恆：亮出的牌最後一定在某人手上或棄牌堆，不會憑空消失。
 */
public class BountifulHarvestCardConservationTest {

    private Game game;
    private Player playerA;
    private Player playerB;
    private Player playerC;
    private Player playerD;

    private Player createPlayer(String id, Role role) {
        return PlayerBuilder.construct()
                .withId(id)
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(General.甘寧))
                .withRoleCard(new RoleCard(role))
                .withHealthStatus(HealthStatus.ALIVE)
                .build();
    }

    /** 牌堆 5 張（亮 4 張、剩 1 張），A 持五穀豐登；bHasWard 決定 B 是否持無懈可擊。 */
    private void setup(boolean bHasWard) {
        game = new Game();
        game.initDeck();
        // Deck 是 Stack：list 最後一張最先被摸
        game.setDeck(new Deck(new ArrayList<>(List.of(
                new Dodge(BHK039),
                new Kill(BS8008), new Peach(BH3029), new Kill(BC2054), new Peach(BH0036)))));
        playerA = createPlayer("player-a", Role.MONARCH);
        playerA.getHand().addCardToHand(asList(new BountifulHarvest(SH3042)));
        playerB = createPlayer("player-b", Role.MINISTER);
        if (bHasWard) {
            playerB.getHand().addCardToHand(asList(new Ward(SSJ011)));
        }
        playerC = createPlayer("player-c", Role.REBEL);
        playerD = createPlayer("player-d", Role.TRAITOR);
        game.setPlayers(asList(playerA, playerB, playerC, playerD));
        game.enterPhase(new Normal(game));
        game.setCurrentRound(new Round(playerA));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
    }

    private int totalCards() {
        int total = game.getDeck().size() + game.getGraveyard().size();
        for (Player p : game.getPlayers()) {
            total += p.getHandSize();
            total += p.getEquipment().getAllEquipmentCards().size();
            total += p.getDelayScrollCards().size();
        }
        return total;
    }

    @DisplayName("""
            Given 甘寧 A B C D，A 出五穀豐登，無人有無懈
            When 四人依序選完
            Then 卡牌總數不變；五穀豐登進棄牌堆，牌堆剩 1 張
            """)
    @Test
    public void normalFullResolution_conservesCards() {
        setup(false);
        int before = totalCards();

        game.playerPlayCard("player-a", SH3042.getCardId(), "", PlayType.ACTIVE.getPlayType());
        assertEquals(1, game.getDeck().size());
        game.playerChooseCardFromBountifulHarvest("player-a", BS8008.getCardId());
        game.playerChooseCardFromBountifulHarvest("player-b", BH3029.getCardId());
        game.playerChooseCardFromBountifulHarvest("player-c", BC2054.getCardId());
        game.playerChooseCardFromBountifulHarvest("player-d", BH0036.getCardId());

        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals(before, totalCards());
        assertEquals(1, game.getGraveyard().size());
        assertTrue(game.getGraveyard().contains(SH3042.getCardId()));
        assertEquals(1, playerA.getHandSize());
        assertEquals(1, playerB.getHandSize());
        assertEquals(1, playerC.getHandSize());
        assertEquals(1, playerD.getHandSize());
    }

    @DisplayName("""
            Given 甘寧 A B C D，A 出五穀豐登，B 有無懈可擊
            When B 用無懈抵銷自己的選牌，其餘人選完
            Then 沒被選走的那張亮出牌進棄牌堆，卡牌總數不變
            """)
    @Test
    public void perTargetWardCancelsOnePick_leftoverGoesToGraveyard() {
        setup(true);
        int before = totalCards();

        game.playerPlayCard("player-a", SH3042.getCardId(), "", PlayType.ACTIVE.getPlayType());
        game.playWardCard("player-b", "", PlayType.SKIP.getPlayType()); // Phase 1
        game.playWardCard("player-b", "", PlayType.SKIP.getPlayType()); // A 的選牌
        game.playerChooseCardFromBountifulHarvest("player-a", BS8008.getCardId());
        game.playWardCard("player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType()); // 抵銷 B 的選牌
        game.playerChooseCardFromBountifulHarvest("player-c", BH3029.getCardId());
        game.playerChooseCardFromBountifulHarvest("player-d", BC2054.getCardId());

        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals(before, totalCards());
        assertTrue(game.getGraveyard().contains(BH0036.getCardId()));
        assertTrue(game.getGraveyard().contains(SH3042.getCardId()));
        assertTrue(game.getGraveyard().contains(SSJ011.getCardId()));
        assertEquals(3, game.getGraveyard().size());
    }

    @DisplayName("""
            Given 甘寧 A B C D，A 出五穀豐登，B 有無懈可擊
            When 最後一位 D 的選牌被無懈抵銷
            Then 剩下那張亮出牌進棄牌堆，卡牌總數不變
            """)
    @Test
    public void lastPickCancelledByWard_leftoverGoesToGraveyard() {
        setup(true);
        int before = totalCards();

        game.playerPlayCard("player-a", SH3042.getCardId(), "", PlayType.ACTIVE.getPlayType());
        game.playWardCard("player-b", "", PlayType.SKIP.getPlayType()); // Phase 1
        game.playWardCard("player-b", "", PlayType.SKIP.getPlayType());
        game.playerChooseCardFromBountifulHarvest("player-a", BS8008.getCardId());
        game.playWardCard("player-b", "", PlayType.SKIP.getPlayType());
        game.playerChooseCardFromBountifulHarvest("player-b", BH3029.getCardId());
        game.playWardCard("player-b", "", PlayType.SKIP.getPlayType());
        game.playerChooseCardFromBountifulHarvest("player-c", BC2054.getCardId());
        game.playWardCard("player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType()); // 抵銷 D

        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals(before, totalCards());
        assertTrue(game.getGraveyard().contains(BH0036.getCardId()));
        assertEquals(0, playerD.getHandSize());
    }

    @DisplayName("""
            Given 甘寧 A B C D，A 出五穀豐登，B 有無懈可擊
            When B 用無懈抵銷整張五穀豐登（牌已亮出）
            Then 亮出的 4 張全部進棄牌堆，卡牌總數不變
            """)
    @Test
    public void wholeCardCancelledByWard_allRevealedCardsGoToGraveyard() {
        setup(true);
        int before = totalCards();

        game.playerPlayCard("player-a", SH3042.getCardId(), "", PlayType.ACTIVE.getPlayType());
        game.playWardCard("player-b", SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());

        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals(before, totalCards());
        for (String id : List.of(BS8008.getCardId(), BH3029.getCardId(), BC2054.getCardId(), BH0036.getCardId())) {
            assertTrue(game.getGraveyard().contains(id), id + " should be in graveyard");
        }
        assertEquals(6, game.getGraveyard().size());
    }
}
