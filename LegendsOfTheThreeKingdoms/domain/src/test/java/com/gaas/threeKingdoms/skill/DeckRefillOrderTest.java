package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 牌堆不夠時，棄牌洗回後接在剩餘牌堆之下。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class DeckRefillOrderTest extends PassiveSkillTestBase {

    private static final String A = "player-a";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    @Test
    @DisplayName("先摸完原本剩下的牌，再摸洗回的棄牌")
    void remainingCardsFirst() {
        Game game = createGame(General.甘寧, General.關羽, General.張飛, General.甘寧);
        game.setDeck(new Deck(new ArrayList<>(List.of(new Dodge(BH2028)))));
        game.getGraveyard().add(new ArrayList<>(List.of(new Kill(BS8008), new Kill(BS9009), new Kill(BS0010))));
        game.drawCardToPlayer(game.getPlayer(A), false, 2);
        assertEquals(BH2028.getCardId(), game.getPlayer(A).getHand().getCards().get(0).getId());
        assertEquals(2, game.getPlayer(A).getHandSize());
        assertEquals(2, game.getDeck().size());
    }

    @Test
    @DisplayName("觀星：牌堆不夠時先洗回棄牌，看足存活人數張，最上面仍是原本剩下的牌")
    void guanXingRefills() {
        Game game = createGame(General.甘寧, General.諸葛亮, General.甘寧, General.甘寧);
        hand(game, A, new Peach(BH3029));
        game.setDeck(new Deck(new ArrayList<>(List.of(new Kill(BS8008), new Kill(BS9009)))));
        game.getGraveyard().add(new ArrayList<>(List.of(new Kill(BC2054), new Kill(BC3055), new Kill(BC4056), new Kill(BS0010))));
        AskSkillEffectEvent ask = game.finishAction(A).stream().filter(e -> e instanceof AskSkillEffectEvent)
                .map(AskSkillEffectEvent.class::cast).findFirst().orElseThrow();
        assertEquals(4, ask.getDataCardIds().size());
        assertEquals(List.of(BS9009.getCardId(), BS8008.getCardId()), ask.getDataCardIds().subList(0, 2));
    }
}
