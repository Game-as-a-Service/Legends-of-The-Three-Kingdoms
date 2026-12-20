package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskDodgeEvent;
import com.gaas.threeKingdoms.events.AskSkillEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.BlackPommelCard;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 流離的轉移目標必須在大喬的「攻擊範圍」內（武器 + -1 馬，同出殺），且不能是不能成為殺目標的角色（空城）。
 * 座位 a（攻擊者）→ b（大喬）→ c → d；大喬到 c 距離 1、到 d 距離 2。
 */
public class LiuLiAttackRangeTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private Game givenAKillsDaQiao(General generalC) {
        Game game = createGame(General.甘寧, General.大喬, generalC, General.甘寧);
        game.getPlayer("player-a").getHand().addCardToHand(new Kill(BS8008));
        return game;
    }

    private static boolean askedLiuLi(List<DomainEvent> events) {
        return events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent a && "流離".equals(a.getSkillName()));
    }

    private static boolean askedDodge(List<DomainEvent> events, String playerId) {
        return events.stream().anyMatch(e -> e instanceof AskDodgeEvent a && playerId.equals(a.getPlayerId()));
    }

    @DisplayName("大喬裝青釭劍（攻擊範圍 2）、棄手牌 → 可轉給距離 2 的 d")
    @Test
    public void weaponRangeAllowsDistanceTwo() {
        Game game = givenAKillsDaQiao(General.甘寧);
        Player daQiao = game.getPlayer("player-b");
        daQiao.getHand().addCardToHand(new Peach(BH3029));
        daQiao.getEquipment().setWeapon(new BlackPommelCard(ES6019));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        List<DomainEvent> events = game.playerUseSkillEffect("player-b", "流離", "ACCEPT",
                List.of(BH3029.getCardId()), "player-d");

        assertTrue(askedDodge(events, "player-d"), "殺轉給 d：" + events);
        assertEquals(0, daQiao.getHandSize());
    }

    @DisplayName("大喬沒武器 → 不能轉給距離 2 的 d")
    @Test
    public void noWeaponDistanceTwoRejected() {
        Game game = givenAKillsDaQiao(General.甘寧);
        Player daQiao = game.getPlayer("player-b");
        daQiao.getHand().addCardToHand(new Peach(BH3029));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        assertThrows(IllegalArgumentException.class, () -> game.playerUseSkillEffect("player-b", "流離", "ACCEPT",
                List.of(BH3029.getCardId()), "player-d"));
        assertEquals(1, daQiao.getHandSize(), "被拒絕時不棄牌");
    }

    @DisplayName("棄青釭劍發動流離 → 攻擊範圍以棄牌後計算，不能轉給距離 2 的 d")
    @Test
    public void discardWeaponRangeAfterDiscard() {
        Game game = givenAKillsDaQiao(General.甘寧);
        Player daQiao = game.getPlayer("player-b");
        daQiao.getEquipment().setWeapon(new BlackPommelCard(ES6019));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        assertThrows(IllegalArgumentException.class, () -> game.playerUseSkillEffect("player-b", "流離", "ACCEPT",
                List.of(ES6019.getCardId()), "player-d"));
        assertNotNull(daQiao.getEquipment().getWeapon(), "被拒絕時武器仍在");
    }

    @DisplayName("空城諸葛亮（無手牌）→ 不能成為流離的轉移目標")
    @Test
    public void kongChengCannotBeRedirectTarget() {
        Game game = givenAKillsDaQiao(General.諸葛亮);
        Player daQiao = game.getPlayer("player-b");
        daQiao.getHand().addCardToHand(new Peach(BH3029));
        daQiao.getEquipment().setWeapon(new BlackPommelCard(ES6019));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        assertThrows(IllegalArgumentException.class, () -> game.playerUseSkillEffect("player-b", "流離", "ACCEPT",
                List.of(BH3029.getCardId()), "player-c"));
        assertEquals(1, daQiao.getHandSize());
    }

    @DisplayName("範圍內唯一的其他角色是空城諸葛亮 → 不問流離，直接問閃")
    @Test
    public void onlyKongChengInRangeNoLiuLi() {
        Game game = givenAKillsDaQiao(General.諸葛亮);
        game.getPlayer("player-b").getHand().addCardToHand(new Peach(BH3029));

        List<DomainEvent> events = game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        assertFalse(askedLiuLi(events), "不該問流離：" + events);
        assertTrue(askedDodge(events, "player-b"));
    }

    @DisplayName("只有青釭劍可棄、範圍內除攻擊者外只有空城諸葛亮與靠武器才夠得到的 d → 不問流離")
    @Test
    public void onlyWeaponToDiscardNoLiuLi() {
        Game game = givenAKillsDaQiao(General.諸葛亮);
        game.getPlayer("player-b").getEquipment().setWeapon(new BlackPommelCard(ES6019));

        List<DomainEvent> events = game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        assertFalse(askedLiuLi(events), "棄掉武器後 d 不在範圍內，不該問流離：" + events);
        assertTrue(askedDodge(events, "player-b"));
    }
}
