package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 棄牌階段再按一次「結束回合」不能重複通知。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class FinishActionTwiceTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    private static boolean has(List<DomainEvent> events, Class<? extends DomainEvent> type) {
        return events.stream().anyMatch(type::isInstance);
    }

    @Test
    @DisplayName("要棄牌時連按兩次結束回合：第二次被拒絕，照常棄牌後換下一位")
    void finishTwice() {
        Game game = createGame(General.甘寧, General.張遼, General.黃蓋, General.孫權);
        game.getPlayer(A).damage(3);
        hand(game, A, new Kill(BS8008), new Kill(BS9009));
        assertTrue(has(game.finishAction(A), NotifyDiscardEvent.class));

        assertThrows(IllegalStateException.class, () -> game.finishAction(A));

        game.playerDiscardCard(A, List.of(BS8008.getCardId()));
        assertEquals(B, game.getCurrentRoundPlayer().getId());
    }
}
