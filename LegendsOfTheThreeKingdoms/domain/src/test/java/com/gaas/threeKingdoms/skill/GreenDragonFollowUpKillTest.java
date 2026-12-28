package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.handcard.scrollcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 青龍偃月刀追殺是「再使用一張殺」，從頭走一次殺的流程。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class GreenDragonFollowUpKillTest extends PassiveSkillTestBase {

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

    private static boolean has(List<DomainEvent> events, Class<? extends DomainEvent> type) {
        return events.stream().anyMatch(type::isInstance);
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

    private Game firstKill(General attacker, General target, HandCard... attackerHand) {
        Game game = createGame(attacker, target, General.張飛, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new GreenDragonCrescentBladeCard(ES5005));
        hand(game, A, new Kill(BS8008), new Peach(BH3029));
        hand(game, A, attackerHand);
        hand(game, B, new Dodge(BH2028), new Dodge(BHK039), new Peach(BH4030));
        return game;
    }

    private List<DomainEvent> followUp(Game game, PlayCard card) {
        return game.playerUseGreenDragonCrescentBladeEffect(A, AskGreenDragonCrescentBladeEffectEvent.Choice.KILL, card.getCardId());
    }

    @Test
    @DisplayName("馬超：追殺再判一次鐵騎，紅色直接命中")
    void tieQiAgain() {
        Game game = firstKill(General.馬超, General.關羽, new Kill(BS9009));
        deckTop(game, new Kill(BS0010), new Peach(BH6032));
        play(game, A, BS8008, B);
        play(game, B, BH2028, A);
        assertFalse(has(followUp(game, BS9009), AskDodgeEvent.class));
        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("大喬：第一張放棄流離，追殺時再問一次，可以轉移")
    void liuLiAgain() {
        Game game = firstKill(General.甘寧, General.大喬, new Kill(BS9009));
        play(game, A, BS8008, B);
        skill(game, B, "流離", "SKIP", null, null);
        play(game, B, BH2028, A);
        assertTrue(asksSkill(followUp(game, BS9009), "流離"));
        skill(game, B, "流離", "ACCEPT", BH4030, C);
        skip(game, C, A);
        assertEquals(3, game.getPlayer(C).getHP());
        assertEquals(4, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("關羽：可以用武聖的紅色牌追殺；不能當殺的牌被拒絕，牌不消耗，可以重選")
    void wuSheng() {
        Game game = firstKill(General.關羽, General.甘寧, new Peach(BH6032), new Contentment(SS6006));
        play(game, A, BS8008, B);
        play(game, B, BH2028, A);
        assertThrows(IllegalArgumentException.class, () -> followUp(game, SS6006));
        assertTrue(game.getPlayer(A).getHand().getCard(SS6006.getCardId()).isPresent());
        assertTrue(has(followUp(game, BH6032), AskDodgeEvent.class));
        skip(game, B, A);
        assertEquals(3, game.getPlayer(B).getHP());
        assertTrue(game.getGraveyard().contains(BH6032.getCardId()));
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("趙雲：可以用龍膽的閃追殺")
    void longDan() {
        Game game = firstKill(General.趙雲, General.甘寧, new Dodge(BD2080));
        play(game, A, BS8008, B);
        play(game, B, BH2028, A);
        assertTrue(has(followUp(game, BD2080), AskDodgeEvent.class));
        play(game, B, BHK039, A);
        assertEquals(4, game.getPlayer(B).getHP());
        game.playerUseGreenDragonCrescentBladeEffect(A, AskGreenDragonCrescentBladeEffectEvent.Choice.SKIP, "");
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("一般情況：追殺照常問閃、可以連續追殺")
    void chain() {
        Game game = firstKill(General.甘寧, General.許褚, new Kill(BS9009), new Kill(BS0010));
        play(game, A, BS8008, B);
        play(game, B, BH2028, A);
        assertTrue(has(followUp(game, BS9009), AskDodgeEvent.class));
        assertEquals(B, active(game));
        play(game, B, BHK039, A);
        followUp(game, BS0010);
        skip(game, B, A);
        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }
}
