package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.GetGeneralCardByOthersEvent;
import com.gaas.threeKingdoms.events.GetMonarchGeneralCardsEvent;
import com.gaas.threeKingdoms.events.InitialEndEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.player.Hand;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 4–8 人局開局流程：身分分配（標準版）→ 主公選將 → 其他人選將 → 主公第一回合。
 * 先前 RoleCard.ROLES 只有 4/5 人，6–8 人 assignRoles NPE；主公沒選的主公武將也直接遺失。
 */
public class BigTableSetupTest {

    private static final Set<String> LORD_IDS = Set.of(
            General.劉備.getGeneralId(), General.曹操.getGeneralId(), General.孫權.getGeneralId());

    private Game createGame(int playerCount) {
        List<Player> players = IntStream.rangeClosed(1, playerCount).mapToObj(i -> {
            Player player = new Player();
            player.setId("player-" + i);
            player.setHand(new Hand());
            return player;
        }).collect(Collectors.toList());
        Game game = new Game("big-table-" + playerCount, players);
        game.initDeck();
        return game;
    }

    private Map<Role, Long> countRoles(Game game) {
        return game.getPlayers().stream()
                .collect(Collectors.groupingBy(p -> p.getRoleCard().getRole(), Collectors.counting()));
    }

    @ParameterizedTest(name = "{0} 人局身分符合標準版")
    @ValueSource(ints = {4, 5, 6, 7, 8})
    void assignRolesFollowsStandardDistribution(int playerCount) {
        Game game = createGame(playerCount);

        game.assignRoles();

        Map<Integer, long[]> expected = Map.of(
                // 主, 忠, 反, 內
                4, new long[]{1, 1, 1, 1},
                5, new long[]{1, 1, 2, 1},
                6, new long[]{1, 1, 3, 1},
                7, new long[]{1, 2, 3, 1},
                8, new long[]{1, 2, 4, 1});
        long[] e = expected.get(playerCount);
        Map<Role, Long> counts = countRoles(game);
        assertEquals(e[0], counts.getOrDefault(Role.MONARCH, 0L), "主公");
        assertEquals(e[1], counts.getOrDefault(Role.MINISTER, 0L), "忠臣");
        assertEquals(e[2], counts.getOrDefault(Role.REBEL, 0L), "反賊");
        assertEquals(e[3], counts.getOrDefault(Role.TRAITOR, 0L), "內奸");
        assertTrue(game.getPlayers().stream().allMatch(p -> p.getRoleCard() != null));
    }

    @ParameterizedTest(name = "{0} 人局拒絕")
    @ValueSource(ints = {1, 2, 3, 9, 10})
    void unsupportedPlayerCountIsRejectedWithClearMessage(int playerCount) {
        Game game = createGame(playerCount);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, game::assignRoles);
        assertTrue(ex.getMessage().contains(String.valueOf(playerCount)), ex.getMessage());
        assertTrue(ex.getMessage().contains("4") && ex.getMessage().contains("8"), ex.getMessage());
    }

    @ParameterizedTest(name = "{0} 人局從選將走到主公第一回合")
    @ValueSource(ints = {4, 5, 6, 7, 8})
    void fullSetupReachesMonarchFirstTurn(int playerCount) {
        Game game = createGame(playerCount);
        game.assignRoles();
        String monarchId = game.getMonarchPlayerId();

        // 主公：5 張候選 = 3 主公武將 + 2 張其他
        GetMonarchGeneralCardsEvent monarchOffer = game.getMonarchCanChooseGeneralCards();
        List<String> monarchCandidateIds = ids(monarchOffer.getGeneralCardsList());
        assertEquals(5, monarchCandidateIds.size());
        assertEquals(5, new HashSet<>(monarchCandidateIds).size(), "主公候選不得重複");
        assertTrue(monarchCandidateIds.containsAll(LORD_IDS), "主公候選須含劉備/曹操/孫權");

        List<DomainEvent> monarchEvents = game.monarchChoosePlayerGeneral(monarchId, General.劉備.getGeneralId());

        // 其他人：每人 3 張，彼此不重複，也不含主公已選的劉備
        List<GetGeneralCardByOthersEvent> offers = monarchEvents.stream()
                .filter(GetGeneralCardByOthersEvent.class::isInstance)
                .map(GetGeneralCardByOthersEvent.class::cast)
                .toList();
        assertEquals(playerCount - 1, offers.size());
        List<String> allOfferedIds = new ArrayList<>();
        for (GetGeneralCardByOthersEvent offer : offers) {
            assertNotEquals(monarchId, offer.getPlayerId());
            assertEquals(3, offer.getGeneralCardsList().size(), "每人應有 3 張可選");
            allOfferedIds.addAll(ids(offer.getGeneralCardsList()));
        }
        assertEquals(allOfferedIds.size(), new HashSet<>(allOfferedIds).size(), "其他玩家的武將不得重複");
        assertFalse(allOfferedIds.contains(General.劉備.getGeneralId()), "主公已選的武將不得再發");
        if (playerCount == 8) {
            // 8 人需要 21 張 = 將池 17 + 主公沒選的 4 張，曹操/孫權必定回到將池被發出
            assertTrue(allOfferedIds.contains(General.曹操.getGeneralId()));
            assertTrue(allOfferedIds.contains(General.孫權.getGeneralId()));
        }

        // 每人選將（有甘寧就選甘寧，否則選第一張）
        List<DomainEvent> lastEvents = null;
        for (GetGeneralCardByOthersEvent offer : offers) {
            List<String> offered = ids(offer.getGeneralCardsList());
            String pick = offered.contains(General.甘寧.getGeneralId()) ? General.甘寧.getGeneralId() : offered.get(0);
            lastEvents = game.othersChoosePlayerGeneral(offer.getPlayerId(), pick);
        }
        assertNotNull(lastEvents);
        assertTrue(lastEvents.stream().anyMatch(InitialEndEvent.class::isInstance), "最後一人選完應開局");

        // 開局：主公第一回合、主公 +1 體力上限、其他人起手 4 張、主公摸 2 張後 6 張
        assertEquals("Normal", game.getGamePhase().getPhaseName());
        assertEquals(monarchId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRound().getRoundPhase());
        Player monarch = game.getPlayer(monarchId);
        assertEquals(General.劉備.getHealthPoint() + 1, monarch.getBloodCard().getMaxHp());
        assertEquals(6, monarch.getHandSize());
        game.getPlayers().stream().filter(p -> !p.getId().equals(monarchId))
                .forEach(p -> {
                    assertEquals(4, p.getHandSize(), p.getId() + " 起手應 4 張");
                    assertEquals(p.getGeneralCard().getHealthPoint(), p.getBloodCard().getMaxHp());
                });
        Set<String> generalsInPlay = game.getPlayers().stream()
                .map(p -> p.getGeneralCard().getGeneralId()).collect(Collectors.toSet());
        assertEquals(playerCount, generalsInPlay.size(), "場上武將不得重複");

        // 座位：環狀距離、下一位
        SeatingChart seats = game.getSeatingChart();
        assertEquals(playerCount, seats.getPlayers().size());
        Player first = game.getPlayers().get(0);
        Player last = game.getPlayers().get(playerCount - 1);
        assertEquals(1, seats.calculateDistance(first, last));
        assertEquals(playerCount / 2, seats.calculateDistance(first, game.getPlayers().get(playerCount / 2)));
        assertEquals(first, seats.getNextPlayer(last));
    }

    private static List<String> ids(Collection<GeneralCard> cards) {
        return cards.stream().map(GeneralCard::getGeneralId).collect(Collectors.toList());
    }
}
