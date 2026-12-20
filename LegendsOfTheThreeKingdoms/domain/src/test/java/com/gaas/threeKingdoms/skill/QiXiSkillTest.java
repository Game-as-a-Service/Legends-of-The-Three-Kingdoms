package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskChooseTargetCardEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 甘寧奇襲（標準版）邊界：黑色牌（手牌或裝備區）當過河拆橋，次數與距離不限。
 */
public class QiXiSkillTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private Game createGanNingGame() {
        return createGame(General.甘寧, General.劉備, General.孫權, General.孫權);
    }

    private boolean asksToChooseDismantleCard(List<DomainEvent> events, String targetPlayerId) {
        return events.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent ask
                && AskChooseTargetCardEvent.ASK_CHOOSE_DISMANTLE_CARD.equals(ask.getName())
                && "player-a".equals(ask.getPlayerId())
                && targetPlayerId.equals(ask.getTargetPlayerId()));
    }

    @DisplayName("奇襲不能轉紅色手牌：拋例外、牌留在手上")
    @Test
    public void qiXiRejectsRedHandCard() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Peach(BH3029)); // 紅心
        b.getHand().addCardToHand(new Dodge(BH2028));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(BH3029.getCardId()), "player-b"));

        assertEquals(1, a.getHandSize());
        assertFalse(game.getGraveyard().contains(BH3029.getCardId()));
        assertEquals(1, b.getHandSize());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("奇襲不能轉裝備區的紅色牌：拋例外、裝備留在裝備區")
    @Test
    public void qiXiRejectsRedEquipment() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getEquipment().setWeapon(new QilinBowCard(EH5031)); // 紅心
        b.getHand().addCardToHand(new Dodge(BH2028));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(EH5031.getCardId()), "player-b"));

        assertEquals(EH5031.getCardId(), a.getEquipmentWeaponCard().getId());
        assertEquals(0, a.getHandSize());
        assertFalse(game.getGraveyard().contains(EH5031.getCardId()));
    }

    @DisplayName("奇襲不能以自己為目標：拋例外、牌留在手上")
    @Test
    public void qiXiRejectsSelfTarget() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Dodge(BH2028)));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), "player-a"));

        assertEquals(2, a.getHandSize());
        assertFalse(game.getGraveyard().contains(BS8008.getCardId()));
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("奇襲不能對沒有任何牌（手牌／裝備／判定區）的角色使用")
    @Test
    public void qiXiRejectsTargetWithoutCards() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new Kill(BS8008));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), "player-b"));

        assertEquals(1, a.getHandSize());
        assertFalse(game.getGraveyard().contains(BS8008.getCardId()));
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("奇襲：裝備來源驗證失敗（目標沒牌／目標是自己）→ 裝備裝回去、不進棄牌堆")
    @Test
    public void qiXiEquipmentSourceRestoredWhenValidationFails() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        a.getEquipment().setWeapon(new RepeatingCrossbowCard(ECA066)); // 梅花

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(ECA066.getCardId()), "player-b"));
        assertNotNull(a.getEquipmentWeaponCard(), "驗證失敗要把武器裝回去");
        assertEquals(ECA066.getCardId(), a.getEquipmentWeaponCard().getId());

        // 自己只剩這把連弩：當來源拿掉後自己沒牌，但不論如何都不能以自己為目標
        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(ECA066.getCardId()), "player-a"));
        assertEquals(ECA066.getCardId(), a.getEquipmentWeaponCard().getId());

        assertEquals(0, a.getHandSize(), "來源牌不會跑進手牌");
        assertFalse(game.getGraveyard().contains(ECA066.getCardId()));
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("奇襲：拆目標的手牌（以 targetCardIndex 選）")
    @Test
    public void qiXiDismantlesTargetHandCard() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Kill(BC2054)); // 梅花
        b.getHand().addCardToHand(new Dodge(BH2028));

        List<DomainEvent> events = game.playerUseSkillEffect(
                "player-a", "奇襲", "DISMANTLE", List.of(BC2054.getCardId()), "player-b");
        assertTrue(asksToChooseDismantleCard(events, "player-b"), "沒人有無懈 → 直接請甘寧選牌");

        game.useDismantleEffect("player-a", "player-b", null, 0);

        assertEquals(0, b.getHandSize(), "手牌被拆");
        assertTrue(game.getGraveyard().contains(BH2028.getCardId()));
        assertTrue(game.getGraveyard().contains(BC2054.getCardId()));
        assertEquals(0, a.getHandSize());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("奇襲：拆目標判定區的牌（樂不思蜀）")
    @Test
    public void qiXiDismantlesTargetJudgementCard() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Kill(BS8008));
        b.addDelayScrollCard(new Contentment(SH6045));

        List<DomainEvent> events = game.playerUseSkillEffect(
                "player-a", "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), "player-b");
        assertTrue(asksToChooseDismantleCard(events, "player-b"), "只有判定區有牌也是合法目標");

        game.useDismantleEffect("player-a", "player-b", SH6045.getCardId(), null);

        assertFalse(b.hasAnyDelayScrollCard(), "判定區的樂不思蜀被拆");
        assertTrue(game.getGraveyard().contains(SH6045.getCardId()));
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("奇襲沒有次數限制：同一回合可連續發動三次，且不受距離限制")
    @Test
    public void qiXiUsableSeveralTimesPerTurn() {
        Game game = createGanNingGame();
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        Player c = game.getPlayer("player-c"); // 距離 2
        a.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Kill(BC2054), new Kill(BC3055)));
        b.getHand().addCardToHand(Arrays.asList(new Dodge(BH2028), new Peach(BH3029)));
        c.getHand().addCardToHand(new Peach(BH4030));

        game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), "player-b");
        game.useDismantleEffect("player-a", "player-b", null, 0);
        game.playerUseSkillEffect("player-a", "奇襲", "DISMANTLE", List.of(BC2054.getCardId()), "player-b");
        game.useDismantleEffect("player-a", "player-b", null, 0);
        List<DomainEvent> third = game.playerUseSkillEffect(
                "player-a", "奇襲", "DISMANTLE", List.of(BC3055.getCardId()), "player-c");
        assertTrue(asksToChooseDismantleCard(third, "player-c"));
        game.useDismantleEffect("player-a", "player-c", null, 0);

        assertEquals(0, a.getHandSize());
        assertEquals(0, b.getHandSize());
        assertEquals(0, c.getHandSize());
        assertTrue(game.getGraveyard().contains(BS8008.getCardId()));
        assertTrue(game.getGraveyard().contains(BC2054.getCardId()));
        assertTrue(game.getGraveyard().contains(BC3055.getCardId()));
        assertTrue(game.getTopBehavior().isEmpty());
    }
}
