package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskDodgeEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.EightDiagramTacticEffectEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.EquipmentPlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.scrollcard.ArrowBarrage;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 郭嘉 天妒 × 八卦陣：郭嘉自己穿八卦陣的判定牌生效後，也要收入手牌
 * （原本只有閃電／樂不思蜀判定會觸發天妒）。
 * 判定牌以 deck.add 控制（Stack — list 最後一個元素最先被抽）。
 */
public class TianDuEightDiagramTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private boolean inHand(Player p, String cardId) {
        return p.getHand().getCards().stream().anyMatch(c -> c.getId().equals(cardId));
    }

    private boolean hasTianDuEvent(List<DomainEvent> events, String cardId) {
        return events.stream().anyMatch(e -> e instanceof SkillEffectEvent se
                && "天妒".equals(se.getSkillName()) && se.getDataCardIds().contains(cardId));
    }

    @DisplayName("郭嘉穿八卦陣被殺，判定紅心 → 視為出閃，天妒收判定牌入手")
    @Test
    public void eightDiagramRedJudgementTianDuTakesCard() {
        Game game = createGame(General.甘寧, General.郭嘉, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Kill(BS8008));
        b.getEquipment().setArmor(new EightDiagramTactic(EC2067));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");
        game.getDeck().add(List.of(new Peach(BH3029))); // 紅心：八卦陣成功
        List<DomainEvent> events = game.playerUseEquipment(
                "player-b", EC2067.getCardId(), "player-b", EquipmentPlayType.ACTIVE);

        EightDiagramTacticEffectEvent effect = events.stream()
                .filter(e -> e instanceof EightDiagramTacticEffectEvent)
                .map(e -> (EightDiagramTacticEffectEvent) e).findFirst().orElseThrow();
        assertTrue(effect.isSuccess());
        assertEquals(4, b.getHP(), "視為出閃，不受傷");
        assertTrue(inHand(b, BH3029.getCardId()), "天妒：判定牌應入手");
        assertFalse(game.getGraveyard().contains(BH3029.getCardId()), "判定牌不應留在棄牌堆");
        assertTrue(hasTianDuEvent(events, BH3029.getCardId()), "應發天妒技能事件");
        assertTrue(game.isTopBehaviorEmpty(), "殺已結算完畢");
    }

    @DisplayName("郭嘉穿八卦陣被殺，判定黑桃 → 天妒收判定牌，再照常問閃")
    @Test
    public void eightDiagramBlackJudgementTianDuTakesCardThenAskDodge() {
        Game game = createGame(General.甘寧, General.郭嘉, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Kill(BS8008));
        b.getEquipment().setArmor(new EightDiagramTactic(EC2067));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");
        game.getDeck().add(List.of(new Kill(BS9009))); // 黑桃：八卦陣失敗
        List<DomainEvent> events = game.playerUseEquipment(
                "player-b", EC2067.getCardId(), "player-b", EquipmentPlayType.ACTIVE);

        assertTrue(inHand(b, BS9009.getCardId()), "天妒：判定牌應入手");
        assertFalse(game.getGraveyard().contains(BS9009.getCardId()));
        assertTrue(hasTianDuEvent(events, BS9009.getCardId()));
        int tianDuIndex = indexOf(events, e -> e instanceof SkillEffectEvent se && "天妒".equals(se.getSkillName()));
        int askDodgeIndex = indexOf(events, e -> e instanceof AskDodgeEvent);
        assertTrue(askDodgeIndex >= 0, "八卦陣失敗 → 問閃");
        assertTrue(tianDuIndex < askDodgeIndex, "天妒在問閃之前結算");
        assertEquals("player-b", game.getCurrentRound().getActivePlayer().getId());

        game.playerPlayCard("player-b", "", "player-a", "skip");
        assertEquals(3, b.getHP(), "不出閃 → 受 1 點傷害");
        assertTrue(inHand(b, BS9009.getCardId()));
    }

    @DisplayName("郭嘉穿八卦陣應對萬箭齊發，判定紅心 → 天妒收判定牌，輪詢推進")
    @Test
    public void eightDiagramAgainstArrowBarrageTianDuTakesCard() {
        Game game = createGame(General.甘寧, General.郭嘉, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new ArrowBarrage(SHA040));
        b.getEquipment().setArmor(new EightDiagramTactic(EC2067));

        game.playerPlayCard("player-a", SHA040.getCardId(), "player-a", "active");
        game.getDeck().add(List.of(new Peach(BH3029)));
        List<DomainEvent> events = game.playerUseEquipment(
                "player-b", EC2067.getCardId(), "player-b", EquipmentPlayType.ACTIVE);

        assertEquals(4, b.getHP());
        assertTrue(inHand(b, BH3029.getCardId()), "天妒：判定牌應入手");
        assertFalse(game.getGraveyard().contains(BH3029.getCardId()));
        assertTrue(hasTianDuEvent(events, BH3029.getCardId()));
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId(), "輪詢推進到 C");
    }

    @DisplayName("鬼才替換郭嘉的八卦陣判定 → 天妒收的是替換後的最終判定牌")
    @Test
    public void guiCaiReplacedJudgementTianDuTakesFinalCard() {
        Game game = createGame(General.甘寧, General.郭嘉, General.司馬懿, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new Kill(BS8008));
        b.getEquipment().setArmor(new EightDiagramTactic(EC2067));
        c.getHand().addCardToHand(new Peach(BH3029));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");
        game.getDeck().add(List.of(new Kill(BS9009))); // 原判定黑桃
        game.playerUseEquipment("player-b", EC2067.getCardId(), "player-b", EquipmentPlayType.ACTIVE);
        assertFalse(inHand(b, BS9009.getCardId()), "鬼才詢問中，判定未生效，天妒尚未觸發");

        List<DomainEvent> events = game.playerUseSkillEffect(
                "player-c", "鬼才", "ACCEPT", List.of(BH3029.getCardId()), null);

        assertEquals(4, b.getHP(), "替換成紅心 → 八卦陣成功");
        assertTrue(inHand(b, BH3029.getCardId()), "天妒收替換後的最終判定牌");
        assertFalse(inHand(b, BS9009.getCardId()), "被替換掉的原判定牌不收");
        assertTrue(game.getGraveyard().contains(BS9009.getCardId()), "原判定牌進棄牌堆");
        assertFalse(game.getGraveyard().contains(BH3029.getCardId()));
        assertTrue(hasTianDuEvent(events, BH3029.getCardId()));
    }

    @DisplayName("非郭嘉穿八卦陣 → 判定牌照常進棄牌堆（迴歸保護）")
    @Test
    public void nonGuoJiaEightDiagramJudgementGoesToGraveyard() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new Kill(BS8008));
        b.getEquipment().setArmor(new EightDiagramTactic(EC2067));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");
        game.getDeck().add(List.of(new Peach(BH3029)));
        List<DomainEvent> events = game.playerUseEquipment(
                "player-b", EC2067.getCardId(), "player-b", EquipmentPlayType.ACTIVE);

        assertFalse(inHand(b, BH3029.getCardId()));
        assertTrue(game.getGraveyard().contains(BH3029.getCardId()));
        assertFalse(hasTianDuEvent(events, BH3029.getCardId()));
    }

    private int indexOf(List<DomainEvent> events, java.util.function.Predicate<DomainEvent> p) {
        for (int i = 0; i < events.size(); i++) {
            if (p.test(events.get(i))) return i;
        }
        return -1;
    }
}
