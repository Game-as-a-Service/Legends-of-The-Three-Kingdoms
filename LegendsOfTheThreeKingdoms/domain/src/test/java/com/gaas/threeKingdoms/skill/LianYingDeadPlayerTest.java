package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

public class LianYingDeadPlayerTest extends PassiveSkillTestBase {

    private static final String A = "player-a", D = "player-d";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    @DisplayName("陸遜瀕死、輪到他自己最後一個放棄出桃而死亡：手牌棄光不發動連營，死人手上不能有牌")
    @Test
    void deadLuXunDoesNotDraw() {
        Game game = createGame(General.劉備, General.甘寧, General.孫權, General.陸遜);
        Role[] roles = {Role.MONARCH, Role.MINISTER, Role.REBEL, Role.TRAITOR};
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
        game.getPlayer(A).getHand().addCardToHand(new Kill(BS8008));
        Player luXun = game.getPlayer(D);
        luXun.getHand().addCardToHand(new Dodge(BH2028));
        luXun.getBloodCard().setHp(1);
        int deckSize = game.getDeck().size();

        game.playerPlayCard(A, BS8008.getCardId(), D, PlayType.ACTIVE.getPlayType());
        game.playerPlayCard(D, "", A, PlayType.SKIP.getPlayType());
        for (int i = 0; i < 4 && !luXun.isAlreadyDeath(); i++) {
            List<DomainEvent> events = game.playerPlayCard(game.getActivePlayer().getId(), "", D, PlayType.SKIP.getPlayType());
            assertTrue(events.stream().noneMatch(e -> e instanceof SkillEffectEvent), "死亡時不發動連營");
        }

        assertTrue(luXun.isAlreadyDeath());
        assertFalse(game.isGameOver());
        assertEquals(0, luXun.getHandSize());
        assertEquals(deckSize, game.getDeck().size());
    }
}
