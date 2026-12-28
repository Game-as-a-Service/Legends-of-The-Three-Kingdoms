package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 鐵騎判定紅色、殺直接命中時，仍要先問麒麟弓。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class QilinBowAfterTieQiTest extends PassiveSkillTestBase {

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

    private Game tieQiHits(int targetDamage) {
        Game game = createGame(General.馬超, General.關羽, General.張飛, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new QilinBowCard(EH5031));
        game.getPlayer(B).getEquipment().setMinusOne(new RedRabbitHorse(EH5044));
        if (targetDamage > 0) game.getPlayer(B).damage(targetDamage);
        hand(game, A, new Kill(BS8008), new Peach(BH3029));
        deckTop(game, new Peach(BH6032));
        assertTrue(has(play(game, A, BS8008, B), AskPlayEquipmentEffectEvent.class));
        assertEquals(A, active(game));
        assertEquals(4 - targetDamage, game.getPlayer(B).getHP(), "回應麒麟弓之前還沒扣血");
        return game;
    }

    @Test
    @DisplayName("發動：棄馬再扣血，回到 A 的出牌階段")
    void activate() {
        Game game = tieQiHits(0);
        game.playerUseEquipment(A, EH5031.getCardId(), B, EquipmentPlayType.ACTIVE);
        assertEquals(3, game.getPlayer(B).getHP());
        assertFalse(game.getPlayer(B).hasMountsCard());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("不發動：馬還在，照常扣血")
    void skipBow() {
        Game game = tieQiHits(0);
        game.playerUseEquipment(A, EH5031.getCardId(), B, EquipmentPlayType.SKIP);
        assertEquals(3, game.getPlayer(B).getHP());
        assertTrue(game.getPlayer(B).hasMountsCard());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("目標瀕死被救回：殺已結算完，A 繼續出牌")
    void dyingThenRescued() {
        Game game = tieQiHits(3);
        hand(game, B, new Peach(BH4030));
        game.playerUseEquipment(A, EH5031.getCardId(), B, EquipmentPlayType.ACTIVE);
        skip(game, A, B);
        play(game, B, BH4030, B);
        assertEquals(1, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }

    @Test
    @DisplayName("目標沒有馬：不問，直接扣血")
    void noMount() {
        Game game = createGame(General.馬超, General.關羽, General.張飛, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new QilinBowCard(EH5031));
        hand(game, A, new Kill(BS8008), new Peach(BH3029));
        deckTop(game, new Peach(BH6032));
        assertFalse(has(play(game, A, BS8008, B), AskPlayEquipmentEffectEvent.class));
        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }
}
