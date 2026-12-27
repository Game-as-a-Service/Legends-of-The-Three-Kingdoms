package com.gaas.threeKingdoms.data;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.behavior.BarbarianInvasionBehavior;
import com.gaas.threeKingdoms.behavior.behavior.BountifulHarvestBehavior;
import com.gaas.threeKingdoms.behavior.behavior.DyingAskPeachBehavior;
import com.gaas.threeKingdoms.behavior.behavior.HeavenlyDoubleHalberdKillBehavior;
import com.gaas.threeKingdoms.behavior.behavior.ViperSpearKillBehavior;
import com.gaas.threeKingdoms.e2e.MockUtil;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.basiccard.VirtualKill;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.repository.data.BehaviorData;
import com.gaas.threeKingdoms.rolecard.Role;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static org.junit.jupiter.api.Assertions.*;

public class BehaviorDataTest {

    @Test
    public void testBehaviorToBehaviorDataConversion() {
        // Arrange
        Player playerA = createPlayer(
                "player-a",
                4,
                General.劉備,
                HealthStatus.ALIVE,
                Role.MONARCH,
                new Kill(PlayCard.BS8008), new Peach(PlayCard.BH3029)
        );

        Player playerB = createPlayer(
                "player-b",
                3,
                General.張飛,
                HealthStatus.ALIVE,
                Role.REBEL,
                new Kill(PlayCard.BS9009), new Peach(PlayCard.BH4030)
        );

        List<String> reactionPlayers = Arrays.asList("player-b");

        Game game = MockUtil.initGame("123456", List.of(playerA, playerB), playerA);

        Kill currentPlayCard = new Kill(PlayCard.BS8008);
        Behavior behavior = new BarbarianInvasionBehavior(
                game,
                playerA,
                reactionPlayers,
                playerB,
                "BS8008",
                PlayType.ACTIVE.getPlayType(),
                currentPlayCard
        );

        // Act
        BehaviorData behaviorData = BehaviorData.fromDomain(behavior);

        // Assert
        assertEquals("player-a", behaviorData.getBehaviorPlayerId());
        assertEquals("player-b", behaviorData.getCurrentReactionPlayerId());
        assertEquals("BS8008", behaviorData.getCardId());
        assertEquals("active", behaviorData.getPlayType());
        assertEquals(reactionPlayers, behaviorData.getReactionPlayers());
        assertTrue(behaviorData.isTargetPlayerNeedToResponse());
        assertFalse(behaviorData.isOneRound());
    }

    @Test
    public void testBehaviorDataToBehaviorConversion() {
        // Arrange
        Player playerA = createPlayer(
                "player-a",
                4,
                General.劉備,
                HealthStatus.ALIVE,
                Role.MONARCH,
                new Kill(PlayCard.BS8008), new Peach(PlayCard.BH3029)
        );

        Player playerB = createPlayer(
                "player-b",
                3,
                General.張飛,
                HealthStatus.ALIVE,
                Role.REBEL,
                new Kill(PlayCard.BS9009), new Peach(PlayCard.BH4030)
        );

        List<String> reactionPlayers = Arrays.asList("player-b");

        BehaviorData behaviorData = BehaviorData.builder()
                .behaviorName(BarbarianInvasionBehavior.class.getSimpleName())
                .behaviorPlayerId(playerA.getId())
                .currentReactionPlayerId(playerB.getId())
                .reactionPlayers(reactionPlayers)
                .cardId("BS8008")
                .playType(PlayType.ACTIVE.getPlayType())
                .isTargetPlayerNeedToResponse(true)
                .isOneRound(false)
                .build();

        Game game = initGame("123456", List.of(playerA, playerB), playerB);

        // Act
        Behavior behavior = behaviorData.toDomain(game);

        // Assert
        assertEquals("player-a", behavior.getBehaviorPlayer().getId());
        assertEquals("player-b", behavior.getCurrentReactionPlayer().getId());
        assertEquals("BS8008", behavior.getCardId());
        assertEquals("active", behavior.getPlayType());
        assertEquals(reactionPlayers, behavior.getReactionPlayers());
        assertTrue(behavior.isTargetPlayerNeedToResponse());
        assertFalse(behavior.isOneRound());
    }

    @Test
    public void testBountifulHarvestBehaviorToBehaviorDataConversion() {
        // Arrange
        Player playerA = createPlayer(
                "player-a",
                4,
                General.劉備,
                HealthStatus.ALIVE,
                Role.MONARCH,
                new Kill(PlayCard.BS8008), new Peach(PlayCard.BH3029)
        );

        Player playerB = createPlayer(
                "player-b",
                3,
                General.張飛,
                HealthStatus.ALIVE,
                Role.REBEL,
                new Kill(PlayCard.BS9009), new Peach(PlayCard.BH4030)
        );

        List<String> reactionPlayers = Arrays.asList("player-b");

        Game game = MockUtil.initGame("123456", List.of(playerA, playerB), playerA);

        Kill currentPlayCard = new Kill(PlayCard.BS8008);
        BountifulHarvestBehavior behavior = new BountifulHarvestBehavior(
                game,
                playerA,
                reactionPlayers,
                playerB,
                "BS8008",
                PlayType.ACTIVE.getPlayType(),
                currentPlayCard
        );
        behavior.putParam(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS, Arrays.asList("BS7020", "BS8021", "BS9022"));

        // Act
        BehaviorData behaviorData = BehaviorData.fromDomain(behavior);

        // Assert
        assertEquals("player-a", behaviorData.getBehaviorPlayerId());
        assertEquals("player-b", behaviorData.getCurrentReactionPlayerId());
        assertEquals("BS8008", behaviorData.getCardId());
        assertEquals("active", behaviorData.getPlayType());
        assertEquals(reactionPlayers, behaviorData.getReactionPlayers());
        assertTrue(behaviorData.isTargetPlayerNeedToResponse());
        assertFalse(behaviorData.isOneRound());
        List<String> drawCards = (List<String>) behaviorData.getParams().get(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS);
        List<String> expectedCards = Arrays.asList("BS7020", "BS8021", "BS9022");
        assertEquals(expectedCards, drawCards);
    }

    @Test
    public void testBountifulHarvestBehaviorDataToBehaviorConversion() {
        // Arrange
        Player playerA = createPlayer(
                "player-a",
                4,
                General.劉備,
                HealthStatus.ALIVE,
                Role.MONARCH,
                new Kill(PlayCard.BS8008), new Peach(PlayCard.BH3029)
        );

        Player playerB = createPlayer(
                "player-b",
                3,
                General.張飛,
                HealthStatus.ALIVE,
                Role.REBEL,
                new Kill(PlayCard.BS9009), new Peach(PlayCard.BH4030)
        );

        List<String> reactionPlayers = Arrays.asList("player-b");

        BehaviorData behaviorData = BehaviorData.builder()
                .behaviorName(BountifulHarvestBehavior.class.getSimpleName())
                .behaviorPlayerId(playerA.getId())
                .currentReactionPlayerId(playerB.getId())
                .reactionPlayers(reactionPlayers)
                .cardId("BS8008")
                .playType(PlayType.ACTIVE.getPlayType())
                .isTargetPlayerNeedToResponse(true)
                .isOneRound(false)
                .params(new HashMap<>())
                .build();
        behaviorData.getParams().put(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS, Arrays.asList("BS7020", "BS8021", "BS9022"));
        Game game = initGame("123456", List.of(playerA, playerB), playerB);

        // Act
        Behavior behavior = behaviorData.toDomain(game);

        // Assert
        assertEquals("player-a", behavior.getBehaviorPlayer().getId());
        assertEquals("player-b", behavior.getCurrentReactionPlayer().getId());
        assertEquals("BS8008", behavior.getCardId());
        assertEquals("active", behavior.getPlayType());
        assertEquals(reactionPlayers, behavior.getReactionPlayers());
        assertTrue(behavior.isTargetPlayerNeedToResponse());
        assertFalse(behavior.isOneRound());

        List<String> drawCards = (List<String>) behavior.getParams().get(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS);
        List<String> expectedCards = Arrays.asList("BS7020", "BS8021", "BS9022");
        assertEquals(expectedCards, drawCards);
    }

    @Test
    public void testViperSpearKillBehaviorRoundTrip_PreservesDiscardedCardIds() {
        // Arrange
        Player playerA = createPlayer(
                "player-a",
                4,
                General.劉備,
                HealthStatus.ALIVE,
                Role.MONARCH,
                new Kill(PlayCard.BS8008), new Peach(PlayCard.BH3029)
        );

        Player playerB = createPlayer(
                "player-b",
                3,
                General.張飛,
                HealthStatus.ALIVE,
                Role.REBEL,
                new Peach(PlayCard.BH4030)
        );

        List<String> reactionPlayers = Arrays.asList("player-b");
        List<String> discardedCardIds = Arrays.asList("BH3029", "BS8008");

        Game game = MockUtil.initGame("123456", List.of(playerA, playerB), playerA);

        ViperSpearKillBehavior behavior = new ViperSpearKillBehavior(
                game,
                playerA,
                reactionPlayers,
                playerB,
                new VirtualKill(),
                discardedCardIds
        );

        // Act: fromDomain → toDomain round-trip
        BehaviorData behaviorData = BehaviorData.fromDomain(behavior);
        Behavior restored = behaviorData.toDomain(game);

        // Assert: behaviorData 有正確保留 discardedCardIds
        assertEquals(ViperSpearKillBehavior.class.getSimpleName(), behaviorData.getBehaviorName());
        assertEquals(VirtualKill.VIRTUAL_CARD_ID, behaviorData.getCardId());
        assertEquals("player-a", behaviorData.getBehaviorPlayerId());
        assertEquals("player-b", behaviorData.getCurrentReactionPlayerId());

        // Assert: toDomain 後 discardedCardIds 有被正確還原
        assertInstanceOf(ViperSpearKillBehavior.class, restored);
        ViperSpearKillBehavior restoredViperSpear = (ViperSpearKillBehavior) restored;
        assertEquals(discardedCardIds, restoredViperSpear.getDiscardedCardIds());
        assertEquals("player-a", restoredViperSpear.getBehaviorPlayer().getId());
        assertEquals("player-b", restoredViperSpear.getCurrentReactionPlayer().getId());
        assertEquals(reactionPlayers, restoredViperSpear.getReactionPlayers());
        assertInstanceOf(VirtualKill.class, restoredViperSpear.getCard());
    }

    @Test
    public void testHeavenlyDoubleHalberdKillBehaviorRoundTrip_PreservesMultiTargetState() {
        // Arrange
        Player playerA = createPlayer("player-a", 4, General.劉備, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(PlayCard.BS8008));
        Player playerB = createPlayer("player-b", 4, General.張飛, HealthStatus.ALIVE, Role.REBEL);
        Player playerC = createPlayer("player-c", 4, General.劉備, HealthStatus.ALIVE, Role.MINISTER);

        List<String> reactionPlayers = Arrays.asList("player-b", "player-c");
        Game game = MockUtil.initGame("123456", List.of(playerA, playerB, playerC), playerA);

        HeavenlyDoubleHalberdKillBehavior behavior = new HeavenlyDoubleHalberdKillBehavior(
                game, playerA, reactionPlayers, playerB,
                "BS8008", new Kill(PlayCard.BS8008));

        // Act: fromDomain → toDomain round-trip
        BehaviorData behaviorData = BehaviorData.fromDomain(behavior);
        Behavior restored = behaviorData.toDomain(game);

        // Assert
        assertEquals("HeavenlyDoubleHalberdKillBehavior", behaviorData.getBehaviorName());
        assertEquals("BS8008", behaviorData.getCardId());
        assertEquals(reactionPlayers, behaviorData.getReactionPlayers());
        assertEquals("player-b", behaviorData.getCurrentReactionPlayerId());

        assertInstanceOf(HeavenlyDoubleHalberdKillBehavior.class, restored);
        HeavenlyDoubleHalberdKillBehavior restoredHalberd = (HeavenlyDoubleHalberdKillBehavior) restored;
        assertEquals(reactionPlayers, restoredHalberd.getReactionPlayers());
        assertEquals("player-b", restoredHalberd.getCurrentReactionPlayer().getId());
        assertEquals("player-a", restoredHalberd.getBehaviorPlayer().getId());
        assertInstanceOf(Kill.class, restoredHalberd.getCard());
    }

    @Test
    public void testDyingAskPeachBehaviorRoundTrip_PreservesPeachAskOrderFromCurrentPlayer() {
        // Arrange：A 的回合，C 瀕死 → 求桃順序從當前回合角色 A 開始
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH);
        Player playerB = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Player playerC = createPlayer("player-c", 0, General.甘寧, HealthStatus.DYING, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR);
        Game game = MockUtil.initGame("123456", List.of(playerA, playerB, playerC, playerD), playerA);

        DyingAskPeachBehavior behavior = new DyingAskPeachBehavior(
                game, playerC, List.of(), playerC, "BS8008", PlayType.ACTIVE.getPlayType(), null,
                "BS8008", "player-a", null);
        behavior.setPendingDamagePoints(3);
        List<String> expectedOrder = List.of("player-a", "player-b", "player-c", "player-d");
        assertEquals(expectedOrder, behavior.getReactionPlayers());

        // Act：持久化後，即使還原時的回合狀態不同，仍沿用持久化的求桃順序
        BehaviorData behaviorData = BehaviorData.fromDomain(behavior);
        game.setCurrentRound(new com.gaas.threeKingdoms.round.Round(playerB));
        Behavior restored = behaviorData.toDomain(game);

        // Assert
        assertEquals(expectedOrder, behaviorData.getReactionPlayers());
        assertInstanceOf(DyingAskPeachBehavior.class, restored);
        assertEquals(expectedOrder, restored.getReactionPlayers());
        assertEquals("player-c", restored.getBehaviorPlayer().getId());
        assertEquals(3, ((DyingAskPeachBehavior) restored).getPendingDamagePoints());
    }
}
