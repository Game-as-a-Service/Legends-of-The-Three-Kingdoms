package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 閃電劈中有受傷後技能的角色：先問奸雄／遺計，全部回應完要接回剩餘判定、摸牌，不能停在判定階段。 */
public class LightningDamagedSkillTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    /** 牌堆頂依序為 top，其下補閃。 */
    private static void deckTop(Game game, HandCard... top) {
        List<HandCard> cards = new ArrayList<>(List.of(new Dodge(BH2028), new Dodge(BHK039), new Dodge(BD2080),
                new Dodge(BDJ089), new Dodge(BD2093), new Dodge(BD3094)));
        for (int i = top.length - 1; i >= 0; i--) {
            cards.add(top[i]);
        }
        game.setDeck(new Deck(cards));
    }

    /** a 結束回合，b 的判定區有閃電，判定牌是黑桃 8 → 劈中。 */
    private Game lightningOn(General b, boolean someoneHoldsWard, int damageBefore) {
        Game game = createGame(General.甘寧, b, General.張飛, General.甘寧);
        if (someoneHoldsWard) hand(game, A, new Ward(SSJ011));
        hand(game, B, new Kill(BC2054));
        if (damageBefore > 0) game.getPlayer(B).damage(damageBefore);
        game.getPlayer(B).addDelayScrollCard(new Lightning(SSA014));
        deckTop(game, new Kill(BS8008));
        game.finishAction(A);
        if (someoneHoldsWard) game.playWardCard(A, "", PlayType.SKIP.getPlayType());
        return game;
    }

    private static List<DomainEvent> skipYiJi(Game game) {
        return game.playerUseSkillEffect(B, "遺計", "SKIP", null, null);
    }

    private static boolean has(List<DomainEvent> events, Class<? extends DomainEvent> type) {
        return events.stream().anyMatch(type::isInstance);
    }

    private static void assertInActionPhase(Game game) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(B, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(B, game.getActivePlayer().getId());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @DisplayName("曹操：奸雄回應後 → 摸牌並進入出牌階段（有沒有人持有無懈都一樣）")
    void caoCao(boolean ward) {
        Game game = lightningOn(General.曹操, ward, 0);
        assertEquals(1, game.getPlayer(B).getHP());

        List<DomainEvent> events = game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.ACCEPT);

        assertTrue(has(events, DrawCardEvent.class));
        List<GameStatusEvent> statuses = events.stream().filter(e -> e instanceof GameStatusEvent)
                .map(GameStatusEvent.class::cast).toList();
        assertEquals(1, statuses.size(), "只留接續完的狀態，畫面不會拿到過期的快照");
        assertEquals("Action", statuses.get(0).getRound().getRoundPhase());
        assertInActionPhase(game);
        assertEquals(4, game.getPlayer(B).getHandSize(), "殺 + 閃電 + 摸 2");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @DisplayName("郭嘉：三次遺計問完 → 摸牌並進入出牌階段")
    void guoJia(boolean ward) {
        Game game = lightningOn(General.郭嘉, ward, 0);
        assertEquals(2, game.getPlayer(B).getHandSize(), "殺 + 天妒拿到的判定牌；遺計問完之前還沒摸牌");
        for (int i = 0; i < 3; i++) {
            skipYiJi(game);
        }
        assertInActionPhase(game);
        assertEquals(4, game.getPlayer(B).getHandSize());
        game.playerPlayCard(B, BC2054.getCardId(), A, PlayType.ACTIVE.getPlayType());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    @DisplayName("判定區還有樂不思蜀：奸雄回應完才判定，且照樣生效跳過出牌階段")
    void remainingContentmentIsJudgedAfterwards(boolean ward) {
        Game game = createGame(General.甘寧, General.曹操, General.張飛, General.甘寧);
        if (ward) hand(game, A, new Ward(SSJ011));
        game.getPlayer(B).addDelayScrollCard(new Contentment(SS6006));
        game.getPlayer(B).addDelayScrollCard(new Lightning(SSA014));
        deckTop(game, new Kill(BS8008), new Kill(BS7020));
        game.finishAction(A);
        if (ward) game.playWardCard(A, "", PlayType.SKIP.getPlayType());
        assertTrue(game.getPlayer(B).hasAnyContentmentCard(), "奸雄回應之前樂不思蜀還沒判定");

        game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.SKIP);
        if (ward) game.playWardCard(A, "", PlayType.SKIP.getPlayType());

        assertFalse(game.getPlayer(B).hasAnyContentmentCard());
        assertNotEquals(RoundPhase.Judgement, game.getCurrentRoundPhase());
        assertFalse(B.equals(game.getCurrentRoundPlayer().getId())
                && RoundPhase.Action.equals(game.getCurrentRoundPhase()), "樂不思蜀生效應跳過出牌階段");
    }

    @ParameterizedTest
    @ValueSource(strings = {"曹操", "郭嘉"})
    @DisplayName("劈到瀕死、自己用桃救回：先問受傷後技能，回應完才摸牌")
    void rescuedThenAskedBeforeDrawing(String general) {
        Game game = lightningOn(General.valueOf(general), false, 1);
        hand(game, B, new Peach(BH4030));
        PlayCard peach = BH4030;
        List<DomainEvent> events = game.playerPlayCard(B, peach.getCardId(), B, PlayType.INACTIVE.getPlayType());

        assertEquals(1, game.getPlayer(B).getHP());
        assertFalse(has(events, DrawCardEvent.class), "回應完才摸牌");
        int before = game.getPlayer(B).getHandSize();
        if ("曹操".equals(general)) {
            assertTrue(has(events, AskJianXiongEffectEvent.class));
            game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.SKIP);
        } else {
            assertTrue(has(events, AskSkillEffectEvent.class));
            // 閃電 3 點傷害 → 問 3 次
            for (int i = 0; i < 3; i++) skipYiJi(game);
        }
        assertInActionPhase(game);
        assertEquals(before + 2, game.getPlayer(B).getHandSize());
    }

    @Test
    @DisplayName("鬼才改判成劈中：奸雄回應後同樣接回摸牌")
    void withGuiCai() {
        Game game = createGame(General.司馬懿, General.曹操, General.張飛, General.甘寧);
        hand(game, A, new Kill(BS8008));
        game.getPlayer(B).addDelayScrollCard(new Lightning(SSA014));
        deckTop(game, new Peach(BH6032));
        game.finishAction(A);
        game.playerUseSkillEffect(A, "鬼才", "ACCEPT", List.of(BS8008.getCardId()), null);
        assertEquals(1, game.getPlayer(B).getHP());

        game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.SKIP);

        assertInActionPhase(game);
        assertEquals(2, game.getPlayer(B).getHandSize());
    }
}
