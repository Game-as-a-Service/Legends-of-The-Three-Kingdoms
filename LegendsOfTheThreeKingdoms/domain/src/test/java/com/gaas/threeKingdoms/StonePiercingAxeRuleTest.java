package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.behavior.behavior.WaitingJianXiongResponseBehavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingStonePiercingAxeResponseBehavior;
import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.EquipmentPlayType;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.StonePiercingAxeCard;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 貫石斧規則：
 *   1. 標準版 FAQ：棄置的兩張牌可為手牌或裝備區的牌，但不能是貫石斧本身。
 *   2. 強制命中造成的傷害要能觸發受傷後技能（奸雄 / 反饋 / 剛烈）。
 */
public class StonePiercingAxeRuleTest {

    private Game setupGame(General playerBGeneral) {
        Game game = new Game();
        game.initDeck();
        Player playerA = buildPlayer("player-a", General.甘寧, Role.MONARCH);
        Player playerB = buildPlayer("player-b", playerBGeneral, Role.TRAITOR);
        Player playerC = buildPlayer("player-c", General.甘寧, Role.MINISTER);
        Player playerD = buildPlayer("player-d", General.甘寧, Role.REBEL);
        game.setPlayers(asList(playerA, playerB, playerC, playerD));
        game.enterPhase(new Normal(game));
        game.setCurrentRound(new Round(playerA));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        return game;
    }

    private Player buildPlayer(String id, General general, Role role) {
        return PlayerBuilder.construct()
                .withId(id)
                .withBloodCard(new BloodCard(4))
                .withHand(new Hand())
                .withEquipment(new Equipment())
                .withGeneralCard(new GeneralCard(general))
                .withRoleCard(new RoleCard(role))
                .withHealthStatus(HealthStatus.ALIVE)
                .build();
    }

    /** A 裝備貫石斧 + 手上殺/桃，對 B 出殺、B 出閃 → 停在貫石斧詢問。 */
    private void killDodgedByB(Game game) {
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        game.playerPlayCard("player-b", BH2028.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());
        assertInstanceOf(WaitingStonePiercingAxeResponseBehavior.class, game.peekTopBehavior());
    }

    @DisplayName("棄置的兩張牌含貫石斧本身 → 拋例外，B 不扣血、貫石斧仍在、仍等待貫石斧回應")
    @Test
    public void discardIncludesAxeItself_Rejected() {
        Game game = setupGame(General.甘寧);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029), new Peach(BH4030)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));
        killDodgedByB(game);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseStonePiercingAxeEffect("player-a",
                        AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                        List.of(BH3029.getCardId(), ED5083.getCardId())));

        assertEquals(4, playerB.getHP());
        assertInstanceOf(StonePiercingAxeCard.class, playerA.getEquipmentWeaponCard());
        assertEquals(2, playerA.getHandSize(), "驗證失敗不可先棄掉任何牌");
        assertInstanceOf(WaitingStonePiercingAxeResponseBehavior.class, game.peekTopBehavior());
    }

    @DisplayName("同一張牌重複送兩次 → 拋例外")
    @Test
    public void discardSameCardTwice_Rejected() {
        Game game = setupGame(General.甘寧);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029), new Peach(BH4030)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));
        killDodgedByB(game);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseStonePiercingAxeEffect("player-a",
                        AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                        List.of(BH3029.getCardId(), BH3029.getCardId())));
        assertEquals(4, playerB.getHP());
    }

    @DisplayName("A 除貫石斧外只剩 1 張手牌 → 殺被閃後不詢問貫石斧（貫石斧本身不計入可棄牌）")
    @Test
    public void onlyAxePlusOneHandCard_NotTriggered() {
        Game game = setupGame(General.甘寧);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.playerPlayCard("player-b", BH2028.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());

        assertFalse(events.stream().anyMatch(e -> e instanceof AskStonePiercingAxeEffectEvent));
        assertEquals(4, playerB.getHP());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("八卦陣判定成功視為出閃：A 除貫石斧外只剩 1 張手牌 → 不詢問貫石斧")
    @Test
    public void eightDiagramSuccess_onlyAxePlusOneHandCard_NotTriggered() {
        Game game = setupGame(General.甘寧);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        game.setDeck(new Deck(List.of(new RedRabbitHorse(BH3029)))); // 紅色 → 八卦陣成功
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH4030)));
        playerB.getEquipment().setArmor(new EightDiagramTactic(ES2015));

        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.playerUseEquipment("player-b", ES2015.getCardId(), "player-b", EquipmentPlayType.ACTIVE);

        assertFalse(events.stream().anyMatch(e -> e instanceof AskStonePiercingAxeEffectEvent));
        assertEquals(4, playerB.getHP());
    }

    @DisplayName("A 除貫石斧外有 1 張手牌 + 赤兔馬 → 仍詢問貫石斧，可棄手牌 + 赤兔馬")
    @Test
    public void oneHandCardPlusOtherEquipment_Triggered() {
        Game game = setupGame(General.甘寧);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getEquipment().setMinusOne(new RedRabbitHorse(EH5044));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));
        killDodgedByB(game);

        game.playerUseStonePiercingAxeEffect("player-a",
                AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                List.of(BH3029.getCardId(), EH5044.getCardId()));
        assertEquals(3, playerB.getHP());
        assertInstanceOf(StonePiercingAxeCard.class, playerA.getEquipmentWeaponCard());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("貫石斧強制命中曹操 → 詢問奸雄；接受後曹操獲得殺，stack 清空")
    @Test
    public void forceHitCaoCao_AsksJianXiong() {
        Game game = setupGame(General.曹操);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029), new Peach(BH4030)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));
        killDodgedByB(game);

        List<DomainEvent> events = game.playerUseStonePiercingAxeEffect("player-a",
                AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                List.of(BH3029.getCardId(), BH4030.getCardId()));

        assertEquals(3, playerB.getHP());
        assertTrue(events.stream().anyMatch(e -> e instanceof AskJianXiongEffectEvent), "應詢問奸雄");
        assertInstanceOf(WaitingJianXiongResponseBehavior.class, game.peekTopBehavior());
        assertEquals(1, game.getTopBehavior().size(), "貫石斧與殺 behavior 應已 pop，只剩奸雄詢問");
        assertEquals("player-b", game.getCurrentRound().getActivePlayer().getId());

        game.playerUseJianXiongEffect("player-b", AskJianXiongEffectEvent.Choice.ACCEPT);

        assertTrue(playerB.getHand().getCard(BS8008.getCardId()).isPresent(), "曹操應獲得造成傷害的殺");
        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("貫石斧強制命中司馬懿 → 詢問反饋；接受後司馬懿取得 A 一張牌，stack 清空")
    @Test
    public void forceHitSimaYi_AsksFanKui() {
        Game game = setupGame(General.司馬懿);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029), new Peach(BH4030), new Dodge(BHK039)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));
        killDodgedByB(game);

        List<DomainEvent> events = game.playerUseStonePiercingAxeEffect("player-a",
                AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                List.of(BH3029.getCardId(), BH4030.getCardId()));

        assertEquals(3, playerB.getHP());
        assertTrue(events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent ask
                && "反饋".equals(ask.getSkillName())), "應詢問反饋");
        assertInstanceOf(WaitingSkillEffectBehavior.class, game.peekTopBehavior());
        assertEquals(1, game.getTopBehavior().size());

        game.playerUseSkillEffect("player-b", "反饋", "ACCEPT", List.of(ED5083.getCardId()), null);

        assertTrue(playerB.getHand().getCard(ED5083.getCardId()).isPresent(), "司馬懿應反饋取得貫石斧");
        assertNull(playerA.getEquipmentWeaponCard());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("貫石斧強制命中夏侯惇 → 詢問剛烈")
    @Test
    public void forceHitXiaHouDun_AsksGangLie() {
        Game game = setupGame(General.夏侯惇);
        Player playerA = game.getPlayer("player-a");
        Player playerB = game.getPlayer("player-b");
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        playerA.getHand().addCardToHand(Arrays.asList(new Kill(BS8008), new Peach(BH3029), new Peach(BH4030)));
        playerB.getHand().addCardToHand(new Dodge(BH2028));
        killDodgedByB(game);

        List<DomainEvent> events = game.playerUseStonePiercingAxeEffect("player-a",
                AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                List.of(BH3029.getCardId(), BH4030.getCardId()));

        assertEquals(3, playerB.getHP());
        assertTrue(events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent ask
                && "剛烈".equals(ask.getSkillName())), "應詢問剛烈");
        assertInstanceOf(WaitingSkillEffectBehavior.class, game.peekTopBehavior());
    }
}
