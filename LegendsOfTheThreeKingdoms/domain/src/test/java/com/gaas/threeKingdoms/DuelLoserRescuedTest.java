package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.events.AskSkillEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.skill.PassiveSkillTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 決鬥中有殺卻選擇不出，因此瀕死、再被桃救回 → 決鬥已結束，回到回合玩家的出牌階段。 */
public class DuelLoserRescuedTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private Game duel(General b, int damageA, int damageB) {
        Game game = createGame(General.甘寧, b, General.張飛, General.甘寧);
        if (damageA > 0) game.getPlayer(A).damage(damageA);
        if (damageB > 0) game.getPlayer(B).damage(damageB);
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new Duel(SSA001), new Kill(BS9009), new Peach(BH3029))));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008), new Peach(BH4030))));
        game.setDeck(new Deck(new ArrayList<>(List.of(new Dodge(BH2028), new Dodge(BHK039), new Dodge(BD2080), new Dodge(BDJ089)))));
        game.playerPlayCard(A, SSA001.getCardId(), B, PlayType.ACTIVE.getPlayType());
        return game;
    }

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    private static void assertBackToActionPhaseOfA(Game game) {
        assertTrue(game.isTopBehaviorEmpty(), "決鬥已結束，不該還有等待中的回應");
        assertEquals(A, game.getActivePlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        game.finishAction(A);
    }

    @Test
    @DisplayName("被決鬥的人不出殺、瀕死後用桃自救")
    void targetRescued() {
        Game game = duel(General.關羽, 0, 3);
        skip(game, B, "");
        skip(game, A, B); // 求桃從回合玩家問起
        game.playerPlayCard(B, BH4030.getCardId(), B, PlayType.INACTIVE.getPlayType());

        assertEquals(1, game.getPlayer(B).getHP());
        assertBackToActionPhaseOfA(game);
    }

    @Test
    @DisplayName("出決鬥的人自己不出殺、瀕死後用桃自救")
    void userRescued() {
        Game game = duel(General.關羽, 3, 0);
        game.playerPlayCard(B, BS8008.getCardId(), "", PlayType.INACTIVE.getPlayType());
        skip(game, A, "");
        game.playerPlayCard(A, BH3029.getCardId(), A, PlayType.INACTIVE.getPlayType());

        assertEquals(1, game.getPlayer(A).getHP());
        assertBackToActionPhaseOfA(game);
    }

    @Test
    @DisplayName("郭嘉被救回後先問遺計，問完回到出牌階段")
    void rescuedGuoJiaThenYiJi() {
        Game game = duel(General.郭嘉, 0, 3);
        skip(game, B, "");
        skip(game, A, B);
        List<DomainEvent> events = game.playerPlayCard(B, BH4030.getCardId(), B, PlayType.INACTIVE.getPlayType());
        assertTrue(events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent));

        game.playerUseSkillEffect(B, "遺計", "SKIP", null, null);
        assertBackToActionPhaseOfA(game);
    }
}
