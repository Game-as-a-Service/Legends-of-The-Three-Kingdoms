package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 流離把殺轉移給別人後，雌雄雙股劍以新目標的性別判斷。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class YinYangSwordsAfterLiuLiTest extends PassiveSkillTestBase {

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

    private static boolean has(List<DomainEvent> events, Class<? extends DomainEvent> type) {
        return events.stream().anyMatch(type::isInstance);
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game liuLiTo(General attacker, General newTarget) {
        Game game = createGame(attacker, General.大喬, newTarget, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new YinYangSwordsCard(ES2002));
        hand(game, A, new Kill(BS8008), new Peach(BH3029));
        hand(game, B, new Dodge(BH2028));
        hand(game, C, new Dodge(BHK039));
        play(game, A, BS8008, B);
        return game;
    }

    @Test
    @DisplayName("新目標是異性：要問攻擊者是否發動")
    void oppositeGender() {
        Game game = liuLiTo(General.孫尚香, General.甘寧);
        assertTrue(has(skill(game, B, "流離", "ACCEPT", BH2028, C), AskActivateYinYangSwordsEvent.class));
        assertEquals(A, active(game));
        game.playerActivateYinYangSwords(A, AskActivateYinYangSwordsEvent.Choice.SKIP);
        play(game, C, BHK039, A);
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("新目標是同性：不問，直接問閃")
    void sameGender() {
        Game game = liuLiTo(General.甘寧, General.張飛);
        List<DomainEvent> events = skill(game, B, "流離", "ACCEPT", BH2028, C);
        assertFalse(has(events, AskActivateYinYangSwordsEvent.class));
        assertTrue(has(events, AskDodgeEvent.class));
        play(game, C, BHK039, A);
        assertActionPhaseOf(game, A);
    }
}
