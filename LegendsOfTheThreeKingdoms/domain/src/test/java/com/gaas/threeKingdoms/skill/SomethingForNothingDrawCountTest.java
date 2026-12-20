package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.DrawCardEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.scrollcard.SomethingForNothing;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.SH7046;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 無中生有固定摸 2 張，不受摸牌階段修正技（英姿 +1／裸衣 -1）影響。
 */
public class SomethingForNothingDrawCountTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private int drawSize(List<DomainEvent> events) {
        return events.stream().filter(e -> e instanceof DrawCardEvent)
                .map(e -> ((DrawCardEvent) e).getSize())
                .findFirst().orElseThrow();
    }

    @DisplayName("周瑜（英姿）出無中生有 → 只摸 2 張，不是 3 張")
    @Test
    public void zhouYuSomethingForNothingDrawsTwo() {
        Game game = createGame(General.周瑜, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new SomethingForNothing(SH7046));

        List<DomainEvent> events = game.playerPlayCard("player-a", SH7046.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());

        assertEquals(2, drawSize(events));
        assertEquals(2, a.getHandSize(), "無中生有打出後 +2：0 + 2 = 2");
    }

    @DisplayName("許褚發動裸衣後出無中生有 → 仍摸 2 張，不是 1 張")
    @Test
    public void xuChuWithLuoYiSomethingForNothingDrawsTwo() {
        Game game = createGame(General.許褚, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        game.playerTakeTurn(a);
        game.playerUseSkillEffect("player-a", "裸衣", "ACCEPT", null, null);
        assertEquals(1, a.getHandSize(), "裸衣：摸牌階段 2 - 1 = 1");

        a.getHand().addCardToHand(new SomethingForNothing(SH7046));
        List<DomainEvent> events = game.playerPlayCard("player-a", SH7046.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());

        assertEquals(2, drawSize(events));
        assertEquals(3, a.getHandSize(), "1 + 無中生有 2 = 3");
    }
}
