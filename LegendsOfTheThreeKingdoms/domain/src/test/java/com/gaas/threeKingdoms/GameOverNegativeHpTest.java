package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.GameOverEvent;
import com.gaas.threeKingdoms.events.SettlementEvent;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.ScrollCard;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Stack;

import static com.gaas.threeKingdoms.Utils.getEvent;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * HP 沒有下限：1 HP 的主公被閃電（3 點）打到 -2。
 * 遊戲結束訊息原本以 HP == 0 反查死者 → 找不到就 NoSuchElementException（最後一個不出桃的請求失敗、遊戲永遠結束不了），
 * 或撈到更早死、停在 0 HP 的玩家 → 訊息錯誤。
 */
public class GameOverNegativeHpTest {

    private Player player(String id, int hp, Role role, Stack<ScrollCard> delayScrolls) {
        PlayerBuilder builder = PlayerBuilder.construct()
                .withId(id)
                .withBloodCard(new BloodCard(hp))
                .withGeneralCard(new GeneralCard(General.甘寧))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(role))
                .withHand(new Hand())
                .withEquipment(new Equipment());
        if (delayScrolls != null) {
            builder.withDelayScrollCards(delayScrolls);
        }
        return builder.build();
    }

    /** a=主公(1 HP、判定區有閃電)，d 結束回合 → a 回合開始閃電命中（黑桃 3）→ HP -2。 */
    private Game monarchStruckByLightning(Player playerB) {
        Game game = new Game();
        game.initDeck();
        List<HandCard> deck = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            deck.add(new Dismantle(SS3003)); // 黑桃 3：閃電命中
        }
        game.setDeck(new Deck(deck));

        Stack<ScrollCard> delayScrolls = new Stack<>();
        delayScrolls.push(new Lightning(SSA014));
        Player playerA = player("player-a", 1, Role.MONARCH, delayScrolls);
        Player playerC = player("player-c", 4, Role.REBEL, null);
        Player playerD = player("player-d", 4, Role.TRAITOR, null);
        game.setPlayers(Arrays.asList(playerA, playerB, playerC, playerD));
        game.setCurrentRound(new Round(playerD));
        game.enterPhase(new Normal(game));
        return game;
    }

    /** 依系統詢問順序，所有人都不出桃，回傳最後一個請求的事件。 */
    private List<DomainEvent> everyoneSkipsPeach(Game game, String dyingPlayerId) {
        List<DomainEvent> events = List.of();
        for (int i = 0; i < 10 && !game.isGameOver(); i++) {
            String asked = game.getCurrentRound().getActivePlayer().getId();
            events = game.playerPlayCard(asked, "", dyingPlayerId, PlayType.SKIP.getPlayType());
        }
        return events;
    }

    @DisplayName("""
            Given 主公 a 1 HP、判定區有閃電，b 忠臣、c 反賊、d 內奸
            When a 回合開始閃電命中（3 點，HP -2），全員不出桃
            Then 不拋例外，遊戲結束，反賊獲勝，訊息列出全員身分
            """)
    @Test
    public void givenMonarchAt1Hp_WhenLightningDeals3AndNobodySaves_ThenRebelsWin() {
        Game game = monarchStruckByLightning(player("player-b", 4, Role.MINISTER, null));

        game.finishAction("player-d");
        assertEquals(-2, game.getPlayer("player-a").getHP());

        List<DomainEvent> events = assertDoesNotThrow(() -> everyoneSkipsPeach(game, "player-a"));

        SettlementEvent settlementEvent = getEvent(events, SettlementEvent.class).orElseThrow(RuntimeException::new);
        assertEquals("player-a", settlementEvent.getPlayerId());
        GameOverEvent gameOverEvent = getEvent(events, GameOverEvent.class).orElseThrow(RuntimeException::new);
        assertEquals(List.of("player-c"), gameOverEvent.getWinners());
        assertEquals("""
                player-a Monarch
                player-b Minister
                player-c Rebel
                player-d Traitor
                反賊獲勝""", gameOverEvent.getMessage());
        assertTrue(game.isGameOver());
    }

    @DisplayName("""
            Given 忠臣 b 已先死亡（停在 0 HP），主公 a 1 HP、判定區有閃電
            When a 回合開始閃電命中（HP -2），全員不出桃
            Then 結算的是主公 a（不是 0 HP 的 b），反賊獲勝訊息正確
            """)
    @Test
    public void givenEarlierDeadPlayerAt0Hp_WhenMonarchDiesBelowZero_ThenMessageIsForMonarch() {
        Player deadMinister = player("player-b", 1, Role.MINISTER, null);
        Game game = monarchStruckByLightning(deadMinister);
        deadMinister.damage(1);
        game.removeDyingPlayer(deadMinister);
        assertEquals(0, deadMinister.getHP());

        game.finishAction("player-d");
        assertEquals(-2, game.getPlayer("player-a").getHP());

        List<DomainEvent> events = everyoneSkipsPeach(game, "player-a");

        SettlementEvent settlementEvent = getEvent(events, SettlementEvent.class).orElseThrow(RuntimeException::new);
        assertEquals("player-a", settlementEvent.getPlayerId());
        GameOverEvent gameOverEvent = getEvent(events, GameOverEvent.class).orElseThrow(RuntimeException::new);
        assertEquals(List.of("player-c"), gameOverEvent.getWinners());
        assertEquals("""
                player-a Monarch
                player-b Minister
                player-c Rebel
                player-d Traitor
                反賊獲勝""", gameOverEvent.getMessage());
        assertTrue(game.isGameOver());
    }
}
