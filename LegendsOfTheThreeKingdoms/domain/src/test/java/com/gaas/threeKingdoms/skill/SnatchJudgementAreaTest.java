package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 順手牽羊可以拿判定區的牌。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class SnatchJudgementAreaTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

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

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game snatchOn(Contentment judgementCard) {
        Game game = createGame(General.甘寧, General.關羽, General.張飛, General.孫權);
        hand(game, A, new Snatch(SS3016), new Peach(BH3029));
        game.getPlayer(B).addDelayScrollCard(judgementCard);
        return game;
    }

    @Test
    @DisplayName("只有判定區有牌的人也能當目標，詢問會列出判定區的牌，選了收進手牌")
    void takeContentment() {
        Game game = snatchOn(new Contentment(SH6045));
        AskChooseTargetCardEvent ask = play(game, A, SS3016, B).stream()
                .filter(e -> e instanceof AskChooseTargetCardEvent).map(AskChooseTargetCardEvent.class::cast).findFirst().orElseThrow();
        assertEquals(List.of(SH6045.getCardId()), ask.getDelayScrollCardIds());
        game.useSnatchEffect(A, B, SH6045.getCardId(), null);
        assertTrue(game.getPlayer(A).getHand().getCard(SH6045.getCardId()).isPresent());
        assertFalse(game.getPlayer(B).hasAnyDelayScrollCard());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("國色當樂不思蜀的方塊牌：拿到的是原本那張牌")
    void takeConvertedContentment() {
        Game game = createGame(General.大喬, General.關羽, General.張飛, General.孫權);
        hand(game, A, new Dodge(BD2080), new Snatch(SS3016), new Peach(BH3029));
        skill(game, A, "國色", "CONTENTMENT", BD2080, B);
        play(game, A, SS3016, B);
        game.useSnatchEffect(A, B, BD2080.getCardId(), null);
        assertInstanceOf(Dodge.class, game.getPlayer(A).getHand().getCard(BD2080.getCardId()).orElseThrow());
        assertFalse(game.getPlayer(B).hasAnyDelayScrollCard());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("手牌、裝備、判定區都沒有牌：不能當目標")
    void nothingToTake() {
        Game game = createGame(General.甘寧, General.關羽, General.張飛, General.孫權);
        hand(game, A, new Snatch(SS3016), new Peach(BH3029));
        assertThrows(IllegalArgumentException.class, () -> play(game, A, SS3016, B));
        assertTrue(game.getPlayer(A).getHand().getCard(SS3016.getCardId()).isPresent());
    }
}
