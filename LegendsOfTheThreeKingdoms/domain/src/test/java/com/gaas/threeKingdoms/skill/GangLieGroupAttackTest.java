package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskPeachEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.HeavenlyDoubleHalberdCard;
import com.gaas.threeKingdoms.handcard.scrollcard.ArrowBarrage;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 南蠻入侵／萬箭齊發／方天畫戟打到夏侯惇，剛烈反傷使用者之後，後面的目標仍要逐一詢問。
 * 座位 a（使用者，反賊）→ b 夏侯惇（內奸）→ c（主公）→ d（反賊）。
 */
public class GangLieGroupAttackTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c", D = "player-d";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    private static String active(Game game) {
        return game.getActivePlayer().getId();
    }

    private static void nobodyGivesPeach(Game game, String dyingId) {
        while (!(game.getGamePhase() instanceof Normal) && !game.isGameOver()) {
            skip(game, active(game), dyingId);
        }
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    /** 出牌 → b 不回應、受傷、發動剛烈（判定黑桃，生效）→ a 選擇受 1 點傷害。 */
    private Game attack(PlayCard card, int attackerDamage) {
        return attack(General.甘寧, card, attackerDamage);
    }

    private Game attack(General attacker, PlayCard card, int attackerDamage) {
        Game game = createGame(attacker, General.夏侯惇, General.張飛, General.孫權);
        Role[] roles = {Role.REBEL, Role.TRAITOR, Role.MONARCH, Role.REBEL};
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
        if (attackerDamage > 0) game.getPlayer(A).damage(attackerDamage);
        game.setDeck(new Deck(new ArrayList<>(List.of(new Dodge(BH2028), new Dodge(BHK039), new Dodge(BD2080),
                new Dodge(BDJ089), new Dodge(BD2093), new Dodge(BD3094), new Dodge(BD4095), new Kill(BS8008)))));
        HandCard played = switch (card) {
            case SS7007 -> new BarbarianInvasion(SS7007);
            case SHA040 -> new ArrowBarrage(SHA040);
            default -> new Kill(BS9009);
        };
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(played)));
        if (card == BS9009) {
            game.getPlayer(A).getEquipment().setWeapon(new HeavenlyDoubleHalberdCard(EDQ103));
            game.playerUseHeavenlyDoubleHalberdKill(A, BS9009.getCardId(), List.of(B, C, D));
        } else {
            game.playerPlayCard(A, card.getCardId(), "", PlayType.ACTIVE.getPlayType());
        }
        skip(game, B, A);
        game.playerUseSkillEffect(B, "剛烈", "ACCEPT", null, null);
        game.playerUseSkillEffect(A, "剛烈", "DAMAGE", null, null);
        return game;
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS7007", "SHA040", "BS9009"})
    @DisplayName("使用者受傷但存活 → 繼續問 c、d")
    void attackerSurvives(String cardId) {
        Game game = attack(PlayCard.valueOf(cardId), 0);
        assertEquals(3, game.getPlayer(A).getHP());
        assertEquals(C, active(game));
        skip(game, C, A);
        assertEquals(D, active(game));
        skip(game, D, A);
        assertEquals(3, game.getPlayer(C).getHP());
        assertEquals(3, game.getPlayer(D).getHP());
        assertActionPhaseOf(game, A);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS7007", "SHA040", "BS9009"})
    @DisplayName("使用者瀕死被救回 → 繼續問 c、d")
    void attackerRescued(String cardId) {
        Game game = attack(PlayCard.valueOf(cardId), 3);
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Peach(BH4030))));
        skip(game, A, A);
        game.playerPlayCard(B, BH4030.getCardId(), A, PlayType.INACTIVE.getPlayType());
        assertEquals(1, game.getPlayer(A).getHP());
        assertEquals(C, active(game));
        skip(game, C, A);
        skip(game, D, A);
        assertActionPhaseOf(game, A);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS7007", "SHA040", "BS9009"})
    @DisplayName("使用者郭嘉受傷 → 先問遺計，再繼續問 c、d")
    void guoJiaAttackerSurvives(String cardId) {
        Game game = attack(General.郭嘉, PlayCard.valueOf(cardId), 0);
        assertEquals(A, active(game));
        game.playerUseSkillEffect(A, "遺計", "SKIP", null, null);
        assertRestAreAsked(game);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS7007", "SHA040", "BS9009"})
    @DisplayName("使用者郭嘉瀕死被救回 → 先問遺計，再繼續問 c、d")
    void guoJiaAttackerRescued(String cardId) {
        Game game = attack(General.郭嘉, PlayCard.valueOf(cardId), 3);
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Peach(BH4030))));
        skip(game, A, A);
        game.playerPlayCard(B, BH4030.getCardId(), A, PlayType.INACTIVE.getPlayType());
        assertEquals(1, game.getPlayer(A).getHP());
        assertEquals(A, active(game));
        game.playerUseSkillEffect(A, "遺計", "SKIP", null, null);
        assertRestAreAsked(game);
    }

    private static void assertRestAreAsked(Game game) {
        assertEquals(C, active(game));
        skip(game, C, A);
        assertEquals(D, active(game));
        skip(game, D, A);
        assertEquals(3, game.getPlayer(C).getHP());
        assertEquals(3, game.getPlayer(D).getHP());
        assertActionPhaseOf(game, A);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SS7007", "SHA040", "BS9009"})
    @DisplayName("使用者死亡 → 仍結算到底，夏侯惇領擊殺反賊的獎勵，接著輪到下一位存活玩家的回合")
    void attackerDies(String cardId) {
        Game game = attack(PlayCard.valueOf(cardId), 3);
        nobodyGivesPeach(game, A);
        assertTrue(game.getPlayer(A).isAlreadyDeath());
        assertEquals(0, game.getPlayer(A).getHandSize(), "死者不能領自己的擊殺獎勵");
        assertEquals(3, game.getPlayer(B).getHandSize(), "殺死反賊的是夏侯惇");
        assertEquals(C, active(game));
        skip(game, C, A);
        assertEquals(D, active(game));
        skip(game, D, A);
        assertEquals(3, game.getPlayer(C).getHP());
        assertEquals(3, game.getPlayer(D).getHP());
        assertActionPhaseOf(game, B);
    }

    @Test
    @DisplayName("使用者死亡後才被南蠻入侵殺死的反賊：死者不領獎勵，牌局繼續")
    void deadAttackerGetsNoReward() {
        Game game = attack(SS7007, 3);
        nobodyGivesPeach(game, A);
        game.getPlayer(D).damage(3);
        skip(game, C, A);
        List<DomainEvent> events = skip(game, D, A);
        assertTrue(events.stream().anyMatch(e -> e instanceof AskPeachEvent));
        nobodyGivesPeach(game, D);
        assertTrue(game.getPlayer(D).isAlreadyDeath());
        assertEquals(0, game.getPlayer(A).getHandSize());
        assertActionPhaseOf(game, B);
    }
}
