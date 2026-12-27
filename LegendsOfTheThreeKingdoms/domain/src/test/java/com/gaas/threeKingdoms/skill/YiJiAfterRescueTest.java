package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 遺計是「每受到 1 點傷害」各問一次；致命傷被救回後補問時，也要照實際點數。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class YiJiAfterRescueTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    /** 牌堆頂依序為 top，其下補閃。 */
    private static void deckTop(Game game, HandCard... top) {
        List<HandCard> cards = new ArrayList<>(List.of(new Dodge(BHK039), new Dodge(BD2080), new Dodge(BDJ089),
                new Dodge(BD2093), new Dodge(BD3094), new Dodge(BD4095), new Dodge(BD5096)));
        for (int i = top.length - 1; i >= 0; i--) {
            cards.add(top[i]);
        }
        game.setDeck(new Deck(cards));
    }

    private static List<DomainEvent> play(Game game, String playerId, PlayCard card, String targetId) {
        return game.playerPlayCard(playerId, card.getCardId(), targetId, PlayType.ACTIVE.getPlayType());
    }

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    private static List<DomainEvent> skill(Game game, String playerId, String name, String choice, PlayCard card, String targetId) {
        return game.playerUseSkillEffect(playerId, name, choice, card == null ? null : List.of(card.getCardId()), targetId);
    }

    private static String active(Game game) {
        return game.getCurrentRound().getActivePlayer().getId();
    }

    private static boolean asksSkill(List<DomainEvent> events, String skillName) {
        return events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent ask && skillName.equals(ask.getSkillName()));
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game lightningKnocksDownGuoJia() {
        Game game = createGame(General.甘寧, General.郭嘉, General.張飛, General.甘寧);
        hand(game, B, new Peach(BH4030));
        game.getPlayer(B).damage(1);
        game.getPlayer(B).addDelayScrollCard(new Lightning(SSA014));
        deckTop(game, new Kill(BS8008));
        game.finishAction(A);
        assertEquals(0, game.getPlayer(B).getHP());
        return game;
    }

    @Test
    @DisplayName("閃電 3 點，救回後問 3 次遺計，問完才摸牌進入出牌階段")
    void lightningThreePoints() {
        Game game = lightningKnocksDownGuoJia();
        assertTrue(asksSkill(play(game, B, BH4030, B), "遺計"));
        assertTrue(asksSkill(skill(game, B, "遺計", "SKIP", null, null), "遺計"), "第 2 次");
        assertTrue(asksSkill(skill(game, B, "遺計", "SKIP", null, null), "遺計"), "第 3 次");
        assertFalse(asksSkill(skill(game, B, "遺計", "SKIP", null, null), "遺計"), "只問 3 次");
        assertActionPhaseOf(game, B);
    }

    @Test
    @DisplayName("裸衣的殺 2 點，救回後問 2 次")
    void luoYiTwoPoints() {
        Game game = createGame(General.甘寧, General.許褚, General.郭嘉, General.甘寧);
        game.getPlayer(C).damage(2);
        hand(game, B, new Kill(BS8008), new Peach(BH3029));
        hand(game, C, new Peach(BH4030));
        deckTop(game);
        game.finishAction(A);
        skill(game, B, "裸衣", "ACCEPT", null, null);
        play(game, B, BS8008, C);
        skip(game, C, B);
        skip(game, B, C);
        assertTrue(asksSkill(play(game, C, BH4030, C), "遺計"));
        assertTrue(asksSkill(skill(game, C, "遺計", "SKIP", null, null), "遺計"), "第 2 次");
        assertFalse(asksSkill(skill(game, C, "遺計", "SKIP", null, null), "遺計"), "只問 2 次");
        assertActionPhaseOf(game, B);
    }

    @Test
    @DisplayName("一般的殺 1 點，救回後只問 1 次")
    void normalKillOnePoint() {
        Game game = createGame(General.甘寧, General.郭嘉, General.張飛, General.甘寧);
        game.getPlayer(B).damage(3);
        hand(game, A, new Kill(BS8008), new Peach(BH3029));
        hand(game, B, new Peach(BH4030));
        play(game, A, BS8008, B);
        skip(game, B, A);
        skip(game, A, B);
        assertTrue(asksSkill(play(game, B, BH4030, B), "遺計"));
        assertFalse(asksSkill(skill(game, B, "遺計", "SKIP", null, null), "遺計"));
        assertActionPhaseOf(game, A);
    }
}
