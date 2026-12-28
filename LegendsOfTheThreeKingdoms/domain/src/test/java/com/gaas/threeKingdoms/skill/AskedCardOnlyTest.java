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

/** 被詢問時只能放棄，或打出自己手上、這次要的那種牌。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class AskedCardOnlyTest extends PassiveSkillTestBase {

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

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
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

    private static void assertRefused(Game game, String playerId, PlayCard card, String targetId) {
        List<String> before = game.getPlayers().stream().map(p -> p.getHand().getAllCardIds() + "/" + p.getHP()).toList();
        assertThrows(RuntimeException.class, () -> play(game, playerId, card, targetId));
        assertEquals(before, game.getPlayers().stream().map(p -> p.getHand().getAllCardIds() + "/" + p.getHP()).toList(), "被拒絕時什麼都不能變");
        assertEquals(playerId, active(game), "還是在問同一個人");
    }

    @Test
    @DisplayName("南蠻入侵問出殺：不能拿閃、別人的殺或牌堆裡的殺來回應")
    void barbarianAsksForOwnKill() {
        Game game = createGame(General.甘寧, General.張遼, General.黃蓋, General.孫權);
        hand(game, A, new BarbarianInvasion(SS7007));
        hand(game, B, new Dodge(BH2028), new Kill(BS9009));
        hand(game, C, new Kill(BS8008));
        play(game, A, SS7007, "");
        assertEquals(B, active(game));

        assertRefused(game, B, BH2028, A);
        assertRefused(game, B, BS8008, A);
        assertRefused(game, B, BC2054, A);

        play(game, B, BS9009, A);
        assertEquals(4, game.getPlayer(B).getHP());
        assertEquals(C, active(game), "自己的殺照常可以出，接著問下一位");
    }

    @Test
    @DisplayName("求桃：不能出殺，也不能用別人手上的桃")
    void dyingAsksForOwnPeach() {
        Game game = createGame(General.甘寧, General.張遼, General.黃蓋, General.孫權);
        game.getPlayer(B).damage(3);
        hand(game, A, new Kill(BS8008), new Kill(BS9009));
        hand(game, C, new Peach(BH3029));
        play(game, A, BS8008, B);
        skip(game, B, A);
        assertEquals(A, active(game), "張遼瀕死，從回合玩家開始問桃");

        assertRefused(game, A, BS9009, B);
        assertRefused(game, A, BH3029, B);

        skip(game, A, B);
        skip(game, B, B);
        play(game, C, BH3029, B);
        assertEquals(1, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("正在問奸雄時不能直接出牌：要先回答，不能把牌打出去")
    void cannotPlayWhileSkillIsAsked() {
        Game game = createGame(General.甘寧, General.曹操, General.黃蓋, General.孫權);
        hand(game, A, new Kill(BS8008));
        hand(game, B, new Kill(BS9009), new Dodge(BH2028));
        play(game, A, BS8008, B);
        skip(game, B, A);
        assertEquals(B, active(game), "曹操受傷，問奸雄");

        assertRefused(game, B, BS9009, A);
        assertThrows(IllegalStateException.class, () -> skip(game, B, A));

        game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.ACCEPT);
        assertTrue(game.getPlayer(B).getHand().getCard(BS8008.getCardId()).isPresent());
        assertActionPhaseOf(game, A);
    }
}
