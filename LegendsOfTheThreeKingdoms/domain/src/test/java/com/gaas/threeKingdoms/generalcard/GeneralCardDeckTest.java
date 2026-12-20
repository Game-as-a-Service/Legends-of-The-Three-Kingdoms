package com.gaas.threeKingdoms.generalcard;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.player.Hand;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** 將池機制：主公沒選的候選放回將池、將池不足時的發將數。 */
public class GeneralCardDeckTest {

    private Game createGame(int playerCount) {
        List<Player> players = IntStream.rangeClosed(1, playerCount).mapToObj(i -> {
            Player player = new Player();
            player.setId("player-" + i);
            player.setHand(new Hand());
            return player;
        }).collect(Collectors.toList());
        Game game = new Game("deck-" + playerCount, players);
        game.initDeck();
        return game;
    }

    @Test
    @DisplayName("主公沒選的候選武將放回將池底部，其餘牌序不變")
    void unchosenMonarchCandidatesReturnToPoolBottom() {
        Game game = createGame(4);
        game.assignRoles();
        GeneralCardDeck deck = game.getGeneralCardDeck();
        int poolBefore = deck.getGeneralStack().size();
        List<String> topBefore = ids(deck.getGeneralStack());

        game.getMonarchCanChooseGeneralCards();
        assertEquals(poolBefore - 5, deck.getGeneralStack().size());

        deck.returnUnchosenMonarchCandidates(General.曹操.getGeneralId());

        assertEquals(poolBefore - 1, deck.getGeneralStack().size());
        List<String> after = ids(deck.getGeneralStack());
        assertFalse(after.contains(General.曹操.getGeneralId()));
        assertTrue(after.contains(General.劉備.getGeneralId()));
        assertTrue(after.contains(General.孫權.getGeneralId()));
        // 原本留在將池的 17 張仍在頂端，順序不變
        assertEquals(topBefore.subList(0, poolBefore - 5), after.subList(4, after.size()));
        assertTrue(deck.getMonarchCandidates().isEmpty());
    }

    @Test
    @DisplayName("將池不夠每人 3 張時改發每人 2 張；連 2 張都不夠則拒絕")
    void offerSizeFallsBackWhenPoolIsShort() {
        GeneralCardDeck deck = new GeneralCardDeck();
        Function<Integer, GeneralCardDeck> fill = n -> {
            deck.getGeneralStack().clear();
            Arrays.stream(General.values()).limit(n).forEach(g -> deck.getGeneralStack().push(new GeneralCard(g)));
            return deck;
        };
        assertEquals(3, fill.apply(21).offerSizeForOthers(7));
        assertEquals(2, fill.apply(20).offerSizeForOthers(7));
        assertEquals(2, fill.apply(14).offerSizeForOthers(7));
        assertThrows(IllegalStateException.class, () -> fill.apply(13).offerSizeForOthers(7));
    }

    @Test
    @DisplayName("標準版身分表涵蓋 4–8 人")
    void roleTableCoversFourToEight() {
        for (int n = 4; n <= 8; n++) {
            assertEquals(n, RoleCard.rolesFor(n).length);
        }
    }

    private static List<String> ids(Collection<GeneralCard> cards) {
        return cards.stream().map(GeneralCard::getGeneralId).collect(Collectors.toList());
    }
}
