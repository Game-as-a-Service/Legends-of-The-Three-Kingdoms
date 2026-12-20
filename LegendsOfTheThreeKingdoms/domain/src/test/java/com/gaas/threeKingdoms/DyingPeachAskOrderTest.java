package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.behavior.behavior.DyingAskPeachBehavior;
import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.AskPeachEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SettlementEvent;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.BlackPommelCard;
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
import java.util.List;
import java.util.Stack;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 標準版求桃順序：角色瀕死時，從當前回合角色開始，依座位順序詢問所有存活角色（含瀕死者自己）。
 */
public class DyingPeachAskOrderTest {

    private static final String SKIP = PlayType.SKIP.getPlayType();

    private Player build(String id, Role role, int hp) {
        return PlayerBuilder.construct().withId(id)
                .withBloodCard(new BloodCard(hp))
                .withGeneralCard(new GeneralCard(General.甘寧))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(role))
                .withHand(new Hand()).withEquipment(new Equipment())
                .withDelayScrollCards(new Stack<>())
                .build();
    }

    private static String askPeachPlayer(List<DomainEvent> events) {
        return events.stream().filter(e -> e instanceof AskPeachEvent).map(e -> ((AskPeachEvent) e).getPlayerId())
                .findFirst().orElseThrow(() -> new AssertionError("missing AskPeachEvent in " + events));
    }

    @DisplayName("A 的回合 A 殺 C 致瀕死（座位 A,B,C,D）→ 求桃順序 A → B → C → D")
    @Test
    public void killOnOwnTurn_AskPeachStartsFromCurrentPlayer() {
        Game game = new Game();
        game.initDeck();
        Player a = build("player-a", Role.MONARCH, 4);
        Player b = build("player-b", Role.MINISTER, 4);
        Player c = build("player-c", Role.REBEL, 1);
        Player d = build("player-d", Role.TRAITOR, 4);
        a.getHand().addCardToHand(List.of(new Kill(BS8008)));
        a.getEquipment().setWeapon(new BlackPommelCard(ES6019)); // 青釭劍：攻擊距離 2，打得到 C
        game.setPlayers(asList(a, b, c, d));
        game.setCurrentRound(new Round(a));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.enterPhase(new Normal(game));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-c", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> dyingEvents = game.playerPlayCard("player-c", "", "player-a", SKIP); // 不出閃 → 瀕死

        DyingAskPeachBehavior dying = (DyingAskPeachBehavior) game.peekTopBehavior();
        assertEquals(List.of("player-a", "player-b", "player-c", "player-d"), dying.getReactionPlayers());
        assertEquals("player-a", askPeachPlayer(dyingEvents), "第一位被問桃的是當前回合角色 A");
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());

        assertEquals("player-b", askPeachPlayer(game.playerPlayCard("player-a", "", "player-c", SKIP)));
        assertEquals("player-c", askPeachPlayer(game.playerPlayCard("player-b", "", "player-c", SKIP)));
        assertEquals("player-d", askPeachPlayer(game.playerPlayCard("player-c", "", "player-c", SKIP)));
        List<DomainEvent> last = game.playerPlayCard("player-d", "", "player-c", SKIP);
        assertTrue(last.stream().anyMatch(e -> e instanceof SettlementEvent), "D 是最後一位，C 死亡");
        assertTrue(c.isAlreadyDeath());
    }

    @DisplayName("B 回合開始閃電判定命中 B 自己致瀕死 → 求桃從當前回合角色 B 開始：B → C → D → A")
    @Test
    public void lightningOnOwnTurn_AskPeachStartsFromDyingCurrentPlayer() {
        Game game = new Game();
        game.initDeck();
        game.setDeck(new Deck(List.of(
                new Dismantle(SS3003), // B 的閃電判定牌（黑桃 3 → 命中）
                new Dismantle(SS3003), new Dismantle(SS3003), new Dismantle(SS3003),
                new Dismantle(SS3003), new Dismantle(SS3003), new Dismantle(SS3003))));
        Player a = build("player-a", Role.MONARCH, 4);
        Stack<ScrollCard> delayScrolls = new Stack<>();
        delayScrolls.push(new Lightning(SSA014));
        Player b = PlayerBuilder.construct().withId("player-b")
                .withBloodCard(new BloodCard(3))
                .withGeneralCard(new GeneralCard(General.甘寧))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(Role.TRAITOR))
                .withHand(new Hand()).withEquipment(new Equipment())
                .withDelayScrollCards(delayScrolls)
                .build();
        Player c = build("player-c", Role.REBEL, 4);
        Player d = build("player-d", Role.MINISTER, 4);
        game.setPlayers(asList(a, b, c, d));
        game.setCurrentRound(new Round(a));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.enterPhase(new Normal(game));

        List<DomainEvent> events = game.finishAction("player-a"); // 輪到 B → 閃電判定 → B 瀕死
        assertEquals(0, b.getHP());
        assertEquals("player-b", game.getCurrentRound().getCurrentRoundPlayer().getId());

        DyingAskPeachBehavior dying = (DyingAskPeachBehavior) game.peekTopBehavior();
        assertEquals(List.of("player-b", "player-c", "player-d", "player-a"), dying.getReactionPlayers());
        assertEquals("player-b", askPeachPlayer(events), "瀕死者就是當前回合角色 → 先問自己");
        assertEquals("player-b", game.getCurrentRound().getActivePlayer().getId());
        assertEquals("player-c", askPeachPlayer(game.playerPlayCard("player-b", "", "player-b", SKIP)));
    }

    @DisplayName("當前回合角色已不在座位表（已死亡）→ 從其座位之後第一位存活角色開始")
    @Test
    public void currentPlayerAlreadyDead_AskPeachStartsFromNextLivingPlayer() {
        Game game = new Game();
        Player a = build("player-a", Role.MONARCH, 4);
        Player b = build("player-b", Role.MINISTER, 4);
        Player c = build("player-c", Role.REBEL, 0);
        Player d = build("player-d", Role.TRAITOR, 4);
        game.setPlayers(asList(a, b, c, d));
        game.setCurrentRound(new Round(a));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        // A 已死亡移出座位表
        game.setSeatingChart(new SeatingChart(new ArrayList<>(List.of(b, c, d))));

        List<String> order = DyingAskPeachBehavior.peachAskOrder(game, c).stream().map(Player::getId).toList();
        assertEquals(List.of("player-b", "player-c", "player-d"), order);
    }
}
