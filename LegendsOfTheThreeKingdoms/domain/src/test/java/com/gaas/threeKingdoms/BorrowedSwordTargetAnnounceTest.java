package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 借刀殺人指定殺的目標後，要先在戰報公告「A 令 B 對 C 出殺」，
 * 讓決定要不要出無懈可擊的玩家知道 B 會殺誰。
 */
public class BorrowedSwordTargetAnnounceTest {

    private static final String EXPECTED_MESSAGE = "借刀殺人：甄姬 令 陸遜 對 周瑜 出殺";

    private Game setUpGame(List<HandCard> borrowedPlayerHand) {
        Game game = new Game();
        game.initDeck();

        Player playerA = PlayerBuilder.construct()
                .withId("player-a")
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withBloodCard(new BloodCard(3))
                .withGeneralCard(new GeneralCard(General.甄姬))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.MONARCH))
                .build();
        playerA.getHand().addCardToHand(List.of(new BorrowedSword(SCK065)));

        Equipment equipmentB = new Equipment();
        equipmentB.setWeapon(new QilinBowCard(EH5031));
        Player playerB = PlayerBuilder.construct()
                .withId("player-b")
                .withHand(new Hand())
                .withEquipment(equipmentB)
                .withBloodCard(new BloodCard(3))
                .withGeneralCard(new GeneralCard(General.陸遜))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.TRAITOR))
                .build();
        playerB.getHand().addCardToHand(borrowedPlayerHand);

        Player playerC = PlayerBuilder.construct()
                .withId("player-c")
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withBloodCard(new BloodCard(3))
                .withGeneralCard(new GeneralCard(General.周瑜))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.TRAITOR))
                .build();

        Player playerD = PlayerBuilder.construct()
                .withId("player-d")
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(General.甘寧))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.REBEL))
                .build();

        game.setPlayers(List.of(playerA, playerB, playerC, playerD));
        game.enterPhase(new Normal(game));
        game.setCurrentRound(new Round(playerA));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.playerPlayCard("player-a", SCK065.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        return game;
    }

    private BorrowedSwordTargetEvent assertAnnounced(List<DomainEvent> events) {
        assertInstanceOf(BorrowedSwordTargetEvent.class, events.get(0), "公告必須是第一個事件（在等待無懈之前）");
        BorrowedSwordTargetEvent event = (BorrowedSwordTargetEvent) events.get(0);
        assertEquals(EXPECTED_MESSAGE, event.getMessage());
        assertEquals("player-a", event.getPlayerId());
        assertEquals("player-b", event.getBorrowedPlayerId());
        assertEquals("player-c", event.getAttackTargetPlayerId());
        assertEquals(SCK065.getCardId(), event.getCardId());
        return event;
    }

    @DisplayName("有人有無懈可擊：等待無懈之前先公告 甄姬 令 陸遜 對 周瑜 出殺")
    @Test
    public void givenSomeoneHasWard_WhenUseBorrowedSwordEffect_ThenAnnounceTargetBeforeWaitForWard() {
        Game game = setUpGame(List.of(new Kill(BS8008), new Ward(SSJ011)));

        List<DomainEvent> events = game.useBorrowedSwordEffect("player-a", "player-b", "player-c");

        assertAnnounced(events);
        int announceIndex = events.indexOf(events.stream().filter(BorrowedSwordTargetEvent.class::isInstance).findFirst().orElseThrow());
        int waitIndex = events.indexOf(events.stream().filter(WaitForWardEvent.class::isInstance).findFirst().orElseThrow());
        assertTrue(announceIndex < waitIndex);
        assertEquals(1, events.stream().filter(BorrowedSwordTargetEvent.class::isInstance).count());
    }

    @DisplayName("沒人有無懈可擊：直接公告後要求 陸遜 對 周瑜 出殺")
    @Test
    public void givenNoWard_WhenUseBorrowedSwordEffect_ThenAnnounceTargetAndAskKill() {
        Game game = setUpGame(List.of(new Kill(BS8008)));

        List<DomainEvent> events = game.useBorrowedSwordEffect("player-a", "player-b", "player-c");

        assertAnnounced(events);
        assertTrue(events.stream().anyMatch(BorrowedSwordEvent.class::isInstance));
        assertEquals(1, events.stream().filter(BorrowedSwordTargetEvent.class::isInstance).count());
    }

    @DisplayName("陸遜 無法出殺：公告後武器直接交給 甄姬")
    @Test
    public void givenBorrowedPlayerCannotKill_WhenUseBorrowedSwordEffect_ThenAnnounceTargetAndWeaponGoesToA() {
        Game game = setUpGame(List.of());

        List<DomainEvent> events = game.useBorrowedSwordEffect("player-a", "player-b", "player-c");

        assertAnnounced(events);
        assertTrue(events.stream().anyMatch(WeaponUsurpationEvent.class::isInstance));
        assertEquals(1, events.stream().filter(BorrowedSwordTargetEvent.class::isInstance).count());
    }
}
