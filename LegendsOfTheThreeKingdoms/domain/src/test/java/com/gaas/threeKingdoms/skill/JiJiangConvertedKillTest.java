package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.handcard.scrollcard.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 激將：蜀將可以用武聖、龍膽當殺的牌代出。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class JiJiangConvertedKillTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c", D = "player-d";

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

    private static List<DomainEvent> skill(Game game, String playerId, String name, String choice, PlayCard card, String targetId) {
        return game.playerUseSkillEffect(playerId, name, choice, card == null ? null : List.of(card.getCardId()), targetId);
    }

    private static String active(Game game) {
        return game.getCurrentRound().getActivePlayer().getId();
    }

    private static boolean has(List<DomainEvent> events, Class<? extends DomainEvent> type) {
        return events.stream().anyMatch(type::isInstance);
    }

    private static void roles(Game game, Role... roles) {
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game barbarianOnLiuBei() {
        Game game = createGame(General.甘寧, General.劉備, General.關羽, General.趙雲);
        roles(game, Role.REBEL, Role.MONARCH, Role.MINISTER, Role.TRAITOR);
        hand(game, A, new BarbarianInvasion(SS7007), new Peach(BH3029));
        hand(game, C, new Peach(BH4030), new Dodge(BD2080));
        hand(game, D, new Dodge(BH2028), new Peach(BH6032));
        play(game, A, SS7007, "");
        return game;
    }

    @Test
    @DisplayName("南蠻入侵：關羽以武聖的紅色牌代出")
    void barbarianWuSheng() {
        Game game = barbarianOnLiuBei();
        skill(game, C, "激將", "ACCEPT", BH4030, null);
        assertEquals(4, game.getPlayer(B).getHP());
        assertTrue(game.getGraveyard().contains(BH4030.getCardId()));
        assertEquals(C, active(game), "劉備已出殺，輪到關羽自己");
    }

    @Test
    @DisplayName("南蠻入侵：趙雲以龍膽的閃代出；桃不能當殺，被拒絕後仍可重選")
    void barbarianLongDan() {
        Game game = barbarianOnLiuBei();
        skill(game, C, "激將", "DECLINE", null, null);
        assertThrows(IllegalArgumentException.class, () -> skill(game, D, "激將", "ACCEPT", BH6032, null));
        assertTrue(game.getPlayer(D).getHand().getCard(BH6032.getCardId()).isPresent());
        skill(game, D, "激將", "ACCEPT", BH2028, null);
        assertEquals(4, game.getPlayer(B).getHP());
    }

    @Test
    @DisplayName("出牌階段：關羽以武聖代出，算劉備這回合的殺")
    void activeKill() {
        Game game = createGame(General.劉備, General.甘寧, General.關羽, General.張遼);
        hand(game, A, new Kill(BS9009), new Peach(BH3029));
        hand(game, C, new Peach(BH4030));
        skill(game, A, "激將", "ACCEPT", null, B);
        assertTrue(has(skill(game, C, "激將", "ACCEPT", BH4030, null), AskDodgeEvent.class));
        skip(game, B, A);
        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
        assertThrows(IllegalStateException.class, () -> play(game, A, BS9009, B));
    }

    @Test
    @DisplayName("借刀殺人：關羽以武聖代劉備對指定目標出殺")
    void borrowedSword() {
        Game game = createGame(General.甘寧, General.劉備, General.張遼, General.關羽);
        roles(game, Role.REBEL, Role.MONARCH, Role.TRAITOR, Role.MINISTER);
        game.getPlayer(B).getEquipment().setWeapon(new BlackPommelCard(ES6019));
        hand(game, A, new BorrowedSword(SCQ064), new Peach(BH3029));
        hand(game, D, new Peach(BH4030));
        play(game, A, SCQ064, B);
        game.useBorrowedSwordEffect(A, B, C);
        skill(game, B, "激將", "ACCEPT", null, null);
        assertTrue(has(skill(game, D, "激將", "ACCEPT", BH4030, null), AskDodgeEvent.class));
        skip(game, C, B);
        assertEquals(3, game.getPlayer(C).getHP());
        assertActionPhaseOf(game, A);
    }
}
