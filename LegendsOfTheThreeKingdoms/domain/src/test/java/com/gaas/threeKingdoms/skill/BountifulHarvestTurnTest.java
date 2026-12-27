package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.BountifulHarvest;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 五穀豐登只有輪到的人能選牌。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class BountifulHarvestTurnTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c", D = "player-d";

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

    private static String active(Game game) {
        return game.getCurrentRound().getActivePlayer().getId();
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game givenHarvest() {
        Game game = createGame(General.甘寧, General.張遼, General.黃蓋, General.孫權);
        hand(game, A, new BountifulHarvest(SH3042));
        deckTop(game, new Kill(BS8008), new Peach(BH3029), new Dodge(BH2028), new Kill(BS9009));
        play(game, A, SH3042, "");
        assertEquals(A, active(game));
        return game;
    }

    @Test
    @DisplayName("最後一位搶先選：被拒絕，後面的人照順序都選得到")
    void lastPlayerCannotChooseFirst() {
        Game game = givenHarvest();

        assertThrows(IllegalStateException.class, () -> game.playerChooseCardFromBountifulHarvest(D, BH3029.getCardId()));

        assertEquals(A, active(game));
        for (var pick : List.of(List.of(A, BS8008), List.of(B, BH3029), List.of(C, BH2028), List.of(D, BS9009))) {
            String playerId = (String) pick.get(0), cardId = ((PlayCard) pick.get(1)).getCardId();
            game.playerChooseCardFromBountifulHarvest(playerId, cardId);
            assertEquals(List.of(cardId), game.getPlayer(playerId).getHand().getAllCardIds());
        }
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("同一個人連選兩次：第二次被拒絕，下一位的牌不會被他決定")
    void samePlayerCannotChooseTwice() {
        Game game = givenHarvest();
        game.playerChooseCardFromBountifulHarvest(A, BS8008.getCardId());

        assertThrows(IllegalStateException.class, () -> game.playerChooseCardFromBountifulHarvest(A, BH3029.getCardId()));

        assertEquals(1, game.getPlayer(A).getHandSize());
        assertEquals(0, game.getPlayer(B).getHandSize());
        assertEquals(B, active(game));
    }

    @Test
    @DisplayName("沒有人在選牌時送出選牌：說明原因，不是內部錯誤")
    void nothingToChoose() {
        Game game = createGame(General.甘寧, General.張遼, General.黃蓋, General.孫權);
        assertThrows(IllegalStateException.class, () -> game.playerChooseCardFromBountifulHarvest(A, BS8008.getCardId()));
    }
}
