package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.GameStatusEvent;
import com.gaas.threeKingdoms.events.HandEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 連營補摸的牌要出現在同一次推播的狀態快照裡（前端手牌只看快照，漏了就要等下一次操作才看得到）。 */
public class LianYingSnapshotTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void assertSnapshotShowsDrawnCard(Game game, List<DomainEvent> events, String luXun) {
        Player player = game.getPlayer(luXun);
        assertEquals(1, player.getHandSize(), "連營摸 1");
        List<GameStatusEvent> statuses = events.stream()
                .filter(e -> e instanceof GameStatusEvent).map(e -> (GameStatusEvent) e).toList();
        assertFalse(statuses.isEmpty());
        for (GameStatusEvent status : statuses) {
            HandEvent hand = status.getSeats().stream().filter(s -> luXun.equals(s.getId())).findFirst().orElseThrow().getHand();
            assertEquals(1, hand.getSize());
            assertEquals(List.of(player.getHand().getCards().get(0).getId()), hand.getCardIds());
        }
    }

    @DisplayName("主動出掉最後一張手牌")
    @Test
    void activePlay() {
        Game game = createGame(General.陸遜, General.劉備, General.孫權, General.孫權);
        game.getPlayer(A).getHand().addCardToHand(new Kill(BS8008));

        assertSnapshotShowsDrawnCard(game, game.playerPlayCard(A, BS8008.getCardId(), B, "active"), A);
    }

    @DisplayName("回應時打出最後一張手牌")
    @Test
    void response() {
        Game game = createGame(General.劉備, General.陸遜, General.孫權, General.孫權);
        game.getPlayer(A).getHand().addCardToHand(new Kill(BS8008));
        game.getPlayer(B).getHand().addCardToHand(new Dodge(BH2028));
        game.playerPlayCard(A, BS8008.getCardId(), B, "active");

        assertSnapshotShowsDrawnCard(game, game.playerPlayCard(B, BH2028.getCardId(), A, "inactive"), B);
    }

    @DisplayName("丈八蛇矛棄掉最後兩張手牌")
    @Test
    void viperSpear() {
        Game game = createGame(General.陸遜, General.劉備, General.孫權, General.孫權);
        game.getPlayer(A).getEquipment().setWeapon(new EighteenSpanViperSpearCard(ESQ025));
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008), new Kill(BS9009))));

        assertSnapshotShowsDrawnCard(game,
                game.playerUseViperSpearKill(A, B, List.of(BS8008.getCardId(), BS9009.getCardId())), A);
    }
}
