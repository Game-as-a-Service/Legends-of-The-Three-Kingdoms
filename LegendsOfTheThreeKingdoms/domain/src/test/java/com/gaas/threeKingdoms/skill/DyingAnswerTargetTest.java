package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 求桃的回應一定算在這次瀕死的人身上，不看請求帶的對象。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class DyingAnswerTargetTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c", D = "player-d";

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

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    private static String active(Game game) {
        return game.getCurrentRound().getActivePlayer().getId();
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game givenBIsDying() {
        Game game = createGame(General.甘寧, General.張遼, General.黃蓋, General.孫權);
        game.getPlayer(B).damage(3);
        hand(game, A, new Kill(BS8008));
        play(game, A, BS8008, B);
        skip(game, B, A);
        assertEquals(0, game.getPlayer(B).getHP());
        return game;
    }

    @Test
    @DisplayName("都不出桃、對象帶錯：死的是瀕死的張遼，不是健康的黃蓋")
    void skipWithWrongTarget() {
        Game game = givenBIsDying();

        for (String playerId : List.of(A, B, C, D)) skip(game, playerId, C);

        assertTrue(game.getPlayer(B).isAlreadyDeath());
        assertFalse(game.getPlayer(C).isAlreadyDeath());
        assertEquals(4, game.getPlayer(C).getHP());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("出桃、對象帶錯或沒帶：救回的是張遼")
    void peachWithWrongTarget() {
        for (String target : new String[]{C, "", null}) {
            Game game = givenBIsDying();
            game.getPlayer(C).damage(1);
            hand(game, A, new Peach(BH3029));

            play(game, A, BH3029, target);

            assertEquals(1, game.getPlayer(B).getHP());
            assertEquals(3, game.getPlayer(C).getHP());
            assertActionPhaseOf(game, A);
        }
    }
}
