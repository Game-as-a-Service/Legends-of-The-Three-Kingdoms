package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.ScrollCard;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.skill.PassiveSkillTestBase;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 回合玩家在自己的回合死亡 → 輪到下一位，下一位判定區有牌時要能判定完、摸牌、繼續。 */
public class RoundPlayerDiesNextTurnTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    /** A（反賊，1 點體力）對 B 出決鬥，B 出殺、A 沒有殺 → A 瀕死，沒有人出桃 → A 死亡，輪到 B。 */
    private Game roundPlayerDies(ScrollCard inJudgementAreaOfB, HandCard judgementCard) {
        Game game = createGame(General.甘寧, General.關羽, General.張飛, General.甘寧);
        Role[] roles = {Role.REBEL, Role.MONARCH, Role.MINISTER, Role.TRAITOR};
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
        game.getPlayer(A).damage(3);
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new Duel(SSA001), new Peach(BH3029))));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008))));
        game.getPlayer(B).addDelayScrollCard(inJudgementAreaOfB);
        List<HandCard> deck = new ArrayList<>(List.of(new Dodge(BH2028), new Dodge(BHK039), new Dodge(BD2080),
                new Dodge(BDJ089), new Dodge(BD2093), new Dodge(BD3094), new Dodge(BD4095), new Dodge(BD5096)));
        // B 殺死反賊會先摸 3 張，判定牌在那之後
        deck.add(judgementCard);
        deck.addAll(List.of(new Kill(BC2054), new Kill(BC3055), new Kill(BC4056)));
        game.setDeck(new Deck(deck));

        game.playerPlayCard(A, SSA001.getCardId(), B, PlayType.ACTIVE.getPlayType());
        game.playerPlayCard(B, BS8008.getCardId(), "", PlayType.INACTIVE.getPlayType());
        for (int i = 0; i < 4 && !(game.getGamePhase() instanceof Normal); i++) {
            game.playerPlayCard(game.getActivePlayer().getId(), "", A, PlayType.SKIP.getPlayType());
        }
        assertTrue(game.getPlayer(A).isAlreadyDeath());
        assertEquals(B, game.getCurrentRoundPlayer().getId());
        return game;
    }

    @Test
    @DisplayName("下一位有閃電（沒劈中）→ 閃電移走、摸 2 張、進入出牌階段")
    void nextPlayerHasLightning() {
        Game game = roundPlayerDies(new Lightning(SSA014), new Peach(BH6032));

        assertTrue(game.isTopBehaviorEmpty());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(B, game.getActivePlayer().getId());
        assertFalse(game.getPlayer(B).hasAnyDelayScrollCard());
        assertEquals(3 + 2, game.getPlayer(B).getHandSize(), "擊殺反賊 3 張 + 摸牌階段 2 張");
        game.finishAction(B);
    }

    @Test
    @DisplayName("下一位有樂不思蜀（生效）→ 照樣摸牌、跳過出牌、進入棄牌階段")
    void nextPlayerHasContentment() {
        Game game = roundPlayerDies(new Contentment(SS6006), new Kill(BS9009));

        assertTrue(game.isTopBehaviorEmpty());
        assertEquals(B, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Discard, game.getCurrentRoundPhase(), "5 張手牌、4 點體力 → 要棄 1 張");
        assertEquals(3 + 2, game.getPlayer(B).getHandSize());
    }
}
