package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 護駕：甄姬可以用傾國的黑色手牌代曹操出閃。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class HuJiaQingGuoTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    private static List<DomainEvent> play(Game game, String playerId, PlayCard card, String targetId) {
        return game.playerPlayCard(playerId, card.getCardId(), targetId, PlayType.ACTIVE.getPlayType());
    }

    private static List<DomainEvent> skill(Game game, String playerId, String name, String choice, PlayCard card, String targetId) {
        return game.playerUseSkillEffect(playerId, name, choice, card == null ? null : List.of(card.getCardId()), targetId);
    }

    private static String active(Game game) {
        return game.getCurrentRound().getActivePlayer().getId();
    }

    private static void roles(Game game, Role... roles) {
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game killCaoCao() {
        Game game = createGame(General.甘寧, General.曹操, General.甄姬, General.張遼);
        roles(game, Role.REBEL, Role.MONARCH, Role.MINISTER, Role.TRAITOR);
        hand(game, A, new Kill(BS8008), new Peach(BH3029));
        hand(game, C, new Kill(BC2054), new Peach(BH4030), new Dodge(BD2080));
        play(game, A, BS8008, B);
        skill(game, B, "護駕", "ACCEPT", null, null);
        assertEquals(C, active(game));
        return game;
    }

    private List<DomainEvent> huJia(Game game, PlayCard card) {
        return game.playerUseHuJiaEffect(C, AskHuJiaEffectEvent.Choice.ACCEPT, card.getCardId());
    }

    @Test
    @DisplayName("黑色手牌當閃：曹操不受傷，牌進棄牌堆，記錄傾國")
    void blackCard() {
        Game game = killCaoCao();
        assertTrue(huJia(game, BC2054).stream().anyMatch(e -> e instanceof SkillEffectEvent s && "傾國".equals(s.getSkillName())));
        assertEquals(4, game.getPlayer(B).getHP());
        assertTrue(game.getGraveyard().contains(BC2054.getCardId()));
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("紅色的桃不能當閃：被拒絕，牌留在手上，仍可改出真的閃")
    void redCardRejected() {
        Game game = killCaoCao();
        assertThrows(IllegalArgumentException.class, () -> huJia(game, BH4030));
        assertTrue(game.getPlayer(C).getHand().getCard(BH4030.getCardId()).isPresent());
        assertEquals(C, active(game));
        huJia(game, BD2080);
        assertEquals(4, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }
}
