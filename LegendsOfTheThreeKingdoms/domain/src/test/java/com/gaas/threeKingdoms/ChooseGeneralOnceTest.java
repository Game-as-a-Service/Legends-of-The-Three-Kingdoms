package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.events.GetGeneralCardByOthersEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.player.Hand;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 同一個座位開了兩個頁面時，兩邊都看得到武將選單，所以後端可能收到第二次選擇。
 */
class ChooseGeneralOnceTest {

    @Test
    @DisplayName("牌局開始後又收到一次選武將：拒絕，所有人的手牌和武將都不變")
    void choosingAgainAfterStartIsRejected() {
        Game game = newGame();
        List<GetGeneralCardByOthersEvent> offers = monarchChooses(game);
        for (GetGeneralCardByOthersEvent offer : offers) {
            game.othersChoosePlayerGeneral(offer.getPlayerId(), offer.getGeneralCardsList().get(0).getGeneralId());
        }
        List<String> before = snapshot(game);
        GetGeneralCardByOthersEvent first = offers.get(0);

        assertThrows(IllegalStateException.class,
                () -> game.othersChoosePlayerGeneral(first.getPlayerId(), first.getGeneralCardsList().get(1).getGeneralId()));

        assertEquals(before, snapshot(game));
    }

    @Test
    @DisplayName("主公選了第二次：拒絕，其他人的選單不會重發")
    void monarchChoosingAgainIsRejected() {
        Game game = newGame();
        monarchChooses(game);

        assertThrows(IllegalStateException.class,
                () -> game.monarchChoosePlayerGeneral(game.getMonarchPlayerId(), General.曹操.getGeneralId()));

        assertEquals(General.劉備.getGeneralId(), game.getPlayer(game.getMonarchPlayerId()).getGeneralCard().getGeneralId());
    }

    @Test
    @DisplayName("每人各選一次：照常開始")
    void everyoneChoosingOnceStartsTheGame() {
        Game game = newGame();
        for (GetGeneralCardByOthersEvent offer : monarchChooses(game)) {
            game.othersChoosePlayerGeneral(offer.getPlayerId(), offer.getGeneralCardsList().get(0).getGeneralId());
        }
        assertEquals(game.getMonarchPlayerId(), game.getCurrentRoundPlayer().getId());
    }

    private static List<GetGeneralCardByOthersEvent> monarchChooses(Game game) {
        return game.monarchChoosePlayerGeneral(game.getMonarchPlayerId(), General.劉備.getGeneralId()).stream()
                .filter(GetGeneralCardByOthersEvent.class::isInstance).map(GetGeneralCardByOthersEvent.class::cast).toList();
    }

    private static List<String> snapshot(Game game) {
        return game.getPlayers().stream().map(p -> p.getId() + p.getGeneralCard().getGeneralId() + p.getHP()
                + p.getHand().getCards().stream().map(c -> c.getId()).toList()).toList();
    }

    private static Game newGame() {
        List<Player> players = new ArrayList<>();
        for (String id : List.of("player-a", "player-b", "player-c", "player-d")) {
            Player player = new Player();
            player.setHand(new Hand());
            player.setId(id);
            players.add(player);
        }
        Game game = new Game("my-id", players);
        game.initDeck();
        game.assignRoles();
        game.getMonarchCanChooseGeneralCards();
        return game;
    }
}
