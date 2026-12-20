package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.exception.DistanceErrorException;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Snatch;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 標準版：殺、順手牽羊、過河拆橋的目標皆為「其他角色」，不能指定自己。
 * 被拒絕的請求不得改變任何狀態（手牌、墓地、behavior stack、出殺次數）。
 */
public class NoSelfTargetTest {

    private Game game;
    private Player playerA;
    private Player playerB;

    @BeforeEach
    public void setUp() {
        game = new Game();
        game.initDeck();
        playerA = createPlayer("player-a", Role.MONARCH);
        playerB = createPlayer("player-b", Role.TRAITOR);
        Player playerC = createPlayer("player-c", Role.TRAITOR);
        Player playerD = createPlayer("player-d", Role.TRAITOR);
        game.setPlayers(asList(playerA, playerB, playerC, playerD));
        game.enterPhase(new Normal(game));
        game.setCurrentRound(new Round(playerA));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
    }

    private Player createPlayer(String id, Role role) {
        return PlayerBuilder.construct()
                .withId(id)
                .withBloodCard(new BloodCard(4))
                .withHand(new Hand())
                .withGeneralCard(new GeneralCard(General.甘寧))
                .withRoleCard(new RoleCard(role))
                .withHealthStatus(HealthStatus.ALIVE)
                .withEquipment(new Equipment())
                .build();
    }

    private void assertStateUnchanged(int handSize, String cardId) {
        assertEquals(handSize, playerA.getHandSize());
        assertTrue(playerA.getHand().getCard(cardId).isPresent());
        assertTrue(game.getTopBehavior().isEmpty());
        assertTrue(game.getGraveyard().isEmpty());
        assertFalse(game.getCurrentRound().isShowKill());
        assertFalse(game.getCurrentRound().isKillPlayedThisTurn());
        assertEquals(4, playerA.getHP());
    }

    @DisplayName("""
            Given A 的回合，A 有殺
            When A 出殺指定自己
            Then 拒絕，狀態不變，A 之後仍可對 B 出殺
            """)
    @Test
    public void killTargetingSelfIsRejectedAndDoesNotConsumeKillCount() {
        playerA.getHand().addCardToHand(List.of(new Kill(BS8008), new Kill(BS9009)));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard(playerA.getId(), BS8008.getCardId(), playerA.getId(), PlayType.ACTIVE.getPlayType()));
        assertStateUnchanged(2, BS8008.getCardId());

        // 出殺次數未被消耗
        assertDoesNotThrow(() ->
                game.playerPlayCard(playerA.getId(), BS8008.getCardId(), playerB.getId(), PlayType.ACTIVE.getPlayType()));
        assertTrue(game.getCurrentRound().isShowKill());
    }

    @DisplayName("""
            Given A 的回合，A 有殺，C 不在攻擊範圍
            When A 出殺指定 C
            Then 拒絕，出殺次數未被消耗，A 之後仍可對 B 出殺
            """)
    @Test
    public void killOutOfRangeIsRejectedAndDoesNotConsumeKillCount() {
        playerA.getHand().addCardToHand(List.of(new Kill(BS8008), new Kill(BS9009)));

        assertThrows(DistanceErrorException.class, () ->
                game.playerPlayCard(playerA.getId(), BS8008.getCardId(), "player-c", PlayType.ACTIVE.getPlayType()));
        assertStateUnchanged(2, BS8008.getCardId());

        assertDoesNotThrow(() ->
                game.playerPlayCard(playerA.getId(), BS8008.getCardId(), playerB.getId(), PlayType.ACTIVE.getPlayType()));
    }

    @DisplayName("""
            Given A 的回合，A 有順手牽羊與其他手牌
            When A 出順手牽羊指定自己
            Then 拒絕，狀態不變
            """)
    @Test
    public void snatchTargetingSelfIsRejected() {
        playerA.getHand().addCardToHand(List.of(new Snatch(SS3016), new Peach(BH3029)));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard(playerA.getId(), SS3016.getCardId(), playerA.getId(), PlayType.ACTIVE.getPlayType()));
        assertStateUnchanged(2, SS3016.getCardId());
    }

    @DisplayName("""
            Given A 的回合，A 有過河拆橋與其他手牌
            When A 出過河拆橋指定自己
            Then 拒絕，狀態不變
            """)
    @Test
    public void dismantleTargetingSelfIsRejected() {
        playerA.getHand().addCardToHand(List.of(new Dismantle(SS3003), new Peach(BH3029)));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard(playerA.getId(), SS3003.getCardId(), playerA.getId(), PlayType.ACTIVE.getPlayType()));
        assertStateUnchanged(2, SS3003.getCardId());
    }

    @DisplayName("""
            Given A 的回合，A 裝備丈八蛇矛，有兩張手牌
            When A 發動丈八蛇矛（兩張手牌當殺）指定自己
            Then 拒絕，手牌未棄、出殺次數未消耗
            """)
    @Test
    public void viperSpearKillTargetingSelfIsRejected() {
        playerA.getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        playerA.getHand().addCardToHand(List.of(new Peach(BH3029), new Dodge(BH2028)));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseViperSpearKill(playerA.getId(), playerA.getId(),
                        List.of(BH3029.getCardId(), BH2028.getCardId())));
        assertStateUnchanged(2, BH3029.getCardId());
    }
}
