package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.player.BloodCard;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 馬超用方天畫戟時鐵騎會讓下一位目標當場受傷：前一位的受傷後技能剛答完，也要能接著結算。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class HalberdTieQiSkillChainTest extends PassiveSkillTestBase {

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

    private static boolean asksSkill(List<DomainEvent> events, String skillName) {
        return events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent ask && skillName.equals(ask.getSkillName()));
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    private Game givenMaChaoWithHalberd(General b, General c) {
        Game game = createGame(General.馬超, b, c, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new HeavenlyDoubleHalberdCard(EDQ103));
        hand(game, A, new Kill(BS8008));
        deckTop(game); // 判定全是紅色：鐵騎每次都生效，不能出閃
        return game;
    }

    private static List<DomainEvent> halberdKill(Game game) {
        return game.playerUseHeavenlyDoubleHalberdKill(A, BS8008.getCardId(), List.of(B, C));
    }

    @DisplayName("第一位夏侯惇放棄剛烈 → 鐵騎讓第二位直接受傷 → 回到馬超出牌，不會卡住")
    @Test
    public void secondTargetHitRightAfterGangLie() {
        Game game = givenMaChaoWithHalberd(General.夏侯惇, General.甘寧);
        assertTrue(asksSkill(halberdKill(game), "剛烈"));

        skill(game, B, "剛烈", "SKIP", null, null);

        assertEquals(3, game.getPlayer(C).getHP());
        assertActionPhaseOf(game, A);
    }

    @DisplayName("第一位夏侯惇放棄剛烈 → 第二位司馬懿受傷 → 照樣問反饋，答完回到馬超出牌")
    @Test
    public void secondTargetSkillStillAsked() {
        Game game = givenMaChaoWithHalberd(General.夏侯惇, General.司馬懿);
        halberdKill(game);

        assertTrue(asksSkill(skill(game, B, "剛烈", "SKIP", null, null), "反饋"));

        skill(game, C, "反饋", "SKIP", null, null);
        assertActionPhaseOf(game, A);
    }

    @DisplayName("第一位曹操放棄奸雄 → 第二位夏侯惇受傷 → 照樣問剛烈，答完回到馬超出牌")
    @Test
    public void secondTargetSkillStillAskedAfterJianXiong() {
        Game game = givenMaChaoWithHalberd(General.曹操, General.夏侯惇);
        halberdKill(game);

        assertTrue(asksSkill(game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.SKIP), "剛烈"));

        skill(game, C, "剛烈", "SKIP", null, null);
        assertActionPhaseOf(game, A);
    }

    @DisplayName("第一位曹操瀕死被救回、放棄奸雄 → 第二位夏侯惇受傷 → 照樣問剛烈，答完回到馬超出牌")
    @Test
    public void secondTargetSkillStillAskedAfterRescue() {
        Game game = givenMaChaoWithHalberd(General.曹操, General.夏侯惇);
        game.getPlayer(B).setBloodCard(new BloodCard(1));
        hand(game, B, new Peach(BH3029));
        halberdKill(game);
        skip(game, A, B);
        play(game, B, BH3029, B);

        assertTrue(asksSkill(game.playerUseJianXiongEffect(B, AskJianXiongEffectEvent.Choice.SKIP), "剛烈"));

        skill(game, C, "剛烈", "SKIP", null, null);
        assertActionPhaseOf(game, A);
    }

    @DisplayName("第一位夏侯惇放棄剛烈 → 第二位的鐵騎判定被問鬼才 → 放棄 → 受傷後回到馬超出牌")
    @Test
    public void guiCaiBetweenTargets() {
        Game game = givenMaChaoWithHalberd(General.夏侯惇, General.司馬懿);
        hand(game, C, new Peach(BH4030));
        assertTrue(asksSkill(halberdKill(game), "鬼才"));
        assertTrue(asksSkill(skill(game, C, "鬼才", "SKIP", null, null), "剛烈"));
        assertTrue(asksSkill(skill(game, B, "剛烈", "SKIP", null, null), "鬼才"));
        assertTrue(asksSkill(skill(game, C, "鬼才", "SKIP", null, null), "反饋"));

        skill(game, C, "反饋", "SKIP", null, null);
        assertActionPhaseOf(game, A);
    }
}
