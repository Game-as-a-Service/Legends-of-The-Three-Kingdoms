package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.round.Stage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 麒麟弓不論發不發動，這張殺都要像一般的殺一樣結算：瀕死求桃、受傷後技能、裸衣加傷、結束後可以繼續出牌。 */
public class QilinBowDamageTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    /** a 裝備麒麟弓，對有一匹馬的 b 出殺，b 不出閃 → 等 a 決定要不要發動麒麟弓。 */
    private Game killWithBow(General attacker, General target, int targetDamage) {
        Game game = createGame(attacker, target, General.張飛, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new QilinBowCard(EH5031));
        game.getPlayer(B).getEquipment().setMinusOne(new RedRabbitHorse(EH5044));
        if (targetDamage > 0) game.getPlayer(B).damage(targetDamage);
        hand(game, A, new Kill(BS8008), new Kill(BS9009));
        game.setDeck(new Deck(new ArrayList<>(List.of(new Dodge(BH2028), new Dodge(BHK039), new Dodge(BD2080),
                new Dodge(BDJ089), new Dodge(BD2093), new Dodge(BD3094), new Dodge(BD4095), new Kill(BS7020)))));
        game.playerPlayCard(A, BS8008.getCardId(), B, PlayType.ACTIVE.getPlayType());
        skip(game, B, A);
        return game;
    }

    private static List<DomainEvent> bow(Game game, EquipmentPlayType choice) {
        return game.playerUseEquipment(A, EH5031.getCardId(), B, choice);
    }

    private static boolean has(List<DomainEvent> events, Class<? extends DomainEvent> type) {
        return events.stream().anyMatch(type::isInstance);
    }

    private static void assertBackToA(Game game) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertInstanceOf(Normal.class, game.getGamePhase());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(Stage.Normal, game.getCurrentRound().getStage());
        assertEquals(A, game.getActivePlayer().getId());
    }

    @ParameterizedTest
    @EnumSource(value = EquipmentPlayType.class, names = {"SKIP", "ACTIVE"})
    @DisplayName("目標剩 1 點體力：要能求桃，救回後不再問一次麒麟弓，回到 a 的出牌階段")
    void dyingTargetCanBeSaved(EquipmentPlayType choice) {
        Game game = killWithBow(General.甘寧, General.關羽, 3);
        hand(game, B, new Peach(BH4030));

        assertTrue(has(bow(game, choice), AskPeachEvent.class));
        assertEquals(0, game.getPlayer(B).getHP());
        skip(game, A, B);
        game.playerPlayCard(B, BH4030.getCardId(), B, PlayType.INACTIVE.getPlayType());

        assertEquals(1, game.getPlayer(B).getHP());
        assertBackToA(game);
        game.finishAction(A);
    }

    @ParameterizedTest
    @EnumSource(value = EquipmentPlayType.class, names = {"SKIP", "ACTIVE"})
    @DisplayName("沒人出桃 → 目標死亡，a 繼續出牌")
    void dyingTargetDies(EquipmentPlayType choice) {
        Game game = killWithBow(General.甘寧, General.關羽, 3);
        bow(game, choice);
        for (int i = 0; i < 4 && !game.getPlayer(B).isAlreadyDeath(); i++) {
            skip(game, game.getActivePlayer().getId(), B);
        }
        assertTrue(game.getPlayer(B).isAlreadyDeath());
        assertBackToA(game);
    }

    @ParameterizedTest
    @CsvSource({"SKIP,司馬懿", "SKIP,夏侯惇", "SKIP,郭嘉", "ACTIVE,司馬懿", "ACTIVE,夏侯惇", "ACTIVE,郭嘉"})
    @DisplayName("反饋、剛烈、遺計照常詢問受傷的人")
    void damagedSkillsAreAsked(EquipmentPlayType choice, General target) {
        Game game = killWithBow(General.甘寧, target, 0);
        assertTrue(has(bow(game, choice), AskSkillEffectEvent.class));
        assertEquals(B, game.getActivePlayer().getId());
        assertEquals(3, game.getPlayer(B).getHP());
    }

    @ParameterizedTest
    @EnumSource(value = EquipmentPlayType.class, names = {"SKIP", "ACTIVE"})
    @DisplayName("曹操可以回應奸雄，回應完回到 a 的出牌階段")
    void caoCaoCanAnswerJianXiong(EquipmentPlayType choice) {
        Game game = killWithBow(General.甘寧, General.曹操, 0);
        assertTrue(has(bow(game, choice), AskJianXiongEffectEvent.class));
        assertEquals(B, game.getActivePlayer().getId());
        game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.ACCEPT);
        assertTrue(game.getPlayer(B).getHand().getCard(BS8008.getCardId()).isPresent());
        assertBackToA(game);
    }

    @Test
    @DisplayName("剛烈反傷的是出殺的人")
    void gangLieHitsTheAttacker() {
        Game game = killWithBow(General.甘寧, General.夏侯惇, 0);
        bow(game, EquipmentPlayType.ACTIVE);
        game.playerUseSkillEffect(B, "剛烈", "ACCEPT", null, null);
        game.playerUseSkillEffect(A, "剛烈", "DAMAGE", null, null);
        assertEquals(3, game.getPlayer(A).getHP());
        assertEquals(3, game.getPlayer(B).getHP());
        assertBackToA(game);
    }

    @ParameterizedTest
    @EnumSource(value = EquipmentPlayType.class, names = {"SKIP", "ACTIVE"})
    @DisplayName("用完麒麟弓後再出一張殺（張飛咆哮），對方仍可以回應")
    void nextKillCanBeAnswered(EquipmentPlayType choice) {
        Game game = killWithBow(General.張飛, General.關羽, 0);
        bow(game, choice);
        assertBackToA(game);
        hand(game, B, new Dodge(BD2093));
        game.playerPlayCard(A, BS9009.getCardId(), B, PlayType.ACTIVE.getPlayType());
        game.playerPlayCard(B, BD2093.getCardId(), A, PlayType.INACTIVE.getPlayType());
        assertEquals(3, game.getPlayer(B).getHP());
        assertBackToA(game);
    }

    @ParameterizedTest
    @EnumSource(value = EquipmentPlayType.class, names = {"SKIP", "ACTIVE"})
    @DisplayName("裸衣的殺：發不發動都是 2 點傷害")
    void luoYiAddsDamage(EquipmentPlayType choice) {
        Game game = createGame(General.甘寧, General.許褚, General.張飛, General.甘寧);
        game.getPlayer(B).getEquipment().setWeapon(new QilinBowCard(EH5031));
        game.getPlayer(C).getEquipment().setMinusOne(new RedRabbitHorse(EH5044));
        hand(game, B, new Kill(BC2054), new Peach(BH4030));
        game.finishAction(A);
        game.playerUseSkillEffect(B, "裸衣", "ACCEPT", null, null);
        game.playerPlayCard(B, BC2054.getCardId(), C, PlayType.ACTIVE.getPlayType());
        skip(game, C, B);
        game.playerUseEquipment(B, EH5031.getCardId(), C, choice);
        assertEquals(2, game.getPlayer(C).getHP());
    }
}
