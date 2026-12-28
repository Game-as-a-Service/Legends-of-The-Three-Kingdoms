package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 突襲從目標手牌隨機抽一張。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class TuXiRandomCardTest extends PassiveSkillTestBase {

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

    @Test
    @DisplayName("不是每次都拿最早入手的那張")
    void takesRandomCard() {
        Set<String> taken = new HashSet<>();
        for (int i = 0; i < 100 && taken.size() < 2; i++) {
            Game game = createGame(General.甘寧, General.張遼, General.甘寧, General.甘寧);
            hand(game, A, new Peach(BH3029));
            hand(game, C, new Kill(BS8008), new Kill(BS9009));
            deckTop(game);
            game.finishAction(A);
            game.playerUseSkillEffect(B, "突襲", "ACCEPT", List.of(C), null);
            assertEquals(1, game.getPlayer(B).getHandSize());
            assertEquals(1, game.getPlayer(C).getHandSize());
            taken.add(game.getPlayer(B).getHand().getCards().get(0).getId());
        }
        assertEquals(2, taken.size());
    }
}
