package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.behavior.behavior.BorrowedSwordBehavior;
import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.BorrowedSwordEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.WeaponUsurpationEvent;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.HexMark;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.ShadowHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.YellowFlash;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.GreenDragonCrescentBladeCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 借刀殺人的目標檢查（實戰卡住的局面）：
 * 座位 甘寧(Scolley) → 甄姬(Dino) → 黃蓋(YangJun) → 大喬(Tux)，甄姬的回合。
 * 黃蓋：諸葛連弩(範圍 1) + 爪黃飛電(+1)；甄姬：八卦陣 + 赤兔(-1)；大喬：青龍偃月刀 + 的盧(+1)。
 * 黃蓋攻擊範圍 1：甄姬 1、大喬 1+1=2、甘寧 2 → 唯一合法的殺目標是借刀者甄姬本人。
 */
public class BorrowedSwordTargetValidationTest {

    private Game givenLiveState(boolean dinoHasDefensiveHorse, boolean yangJunHasKill) {
        Game game = new Game();
        game.initDeck();

        Player scolley = player("Scolley", General.甘寧, Role.MONARCH, new Equipment());

        Equipment dinoEquipment = new Equipment();
        dinoEquipment.setArmor(new EightDiagramTactic(EC2067));
        if (dinoHasDefensiveHorse) {
            dinoEquipment.setPlusOne(new ShadowHorse(ES5018));
        } else {
            dinoEquipment.setMinusOne(new RedRabbitHorse(EH5044));
        }
        Player dino = player("Dino", General.甄姬, Role.TRAITOR, dinoEquipment);
        dino.getHand().addCardToHand(Arrays.asList(new BorrowedSword(SCQ064)));

        Equipment yangJunEquipment = new Equipment();
        yangJunEquipment.setWeapon(new RepeatingCrossbowCard(ECA066));
        yangJunEquipment.setPlusOne(new YellowFlash(EHK052));
        Player yangJun = player("YangJun", General.黃蓋, Role.REBEL, yangJunEquipment);
        if (yangJunHasKill) {
            yangJun.getHand().addCardToHand(Arrays.asList(new Kill(BS8008)));
        }

        Equipment tuxEquipment = new Equipment();
        tuxEquipment.setWeapon(new GreenDragonCrescentBladeCard(ES5005));
        tuxEquipment.setPlusOne(new HexMark(EC5070));
        Player tux = player("Tux", General.大喬, Role.REBEL, tuxEquipment);

        game.setPlayers(asList(scolley, dino, yangJun, tux));
        game.enterPhase(new Normal(game));
        game.setCurrentRound(new Round(dino));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        return game;
    }

    private Player player(String id, General general, Role role, Equipment equipment) {
        return PlayerBuilder.construct()
                .withId(id)
                .withHand(new Hand())
                .withEquipment(equipment)
                .withBloodCard(new BloodCard(general.getHealthPoint()))
                .withGeneralCard(new GeneralCard(general))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(role))
                .build();
    }

    @DisplayName("黃蓋攻擊範圍內只有借刀者甄姬本人 → 合法殺目標清單就是 [Dino]")
    @Test
    public void attackTargetsOfBorrowedPlayer_includeTheUser() {
        Game game = givenLiveState(false, false);

        List<String> targets = game.getBorrowedSwordAttackTargets(game.getPlayer("YangJun")).stream()
                .map(Player::getId).collect(Collectors.toList());

        assertEquals(List.of("Dino"), targets);
    }

    @DisplayName("借刀殺人可以指定借刀者自己為殺的目標：甄姬借黃蓋的刀殺甄姬 → 要求黃蓋對甄姬出殺")
    @Test
    public void borrowedSword_canTargetTheUserAsKillTarget() {
        Game game = givenLiveState(false, true);

        game.playerPlayCard("Dino", SCQ064.getCardId(), "YangJun", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.useBorrowedSwordEffect("Dino", "YangJun", "Dino");

        BorrowedSwordEvent event = events.stream()
                .filter(e -> e instanceof BorrowedSwordEvent)
                .map(e -> (BorrowedSwordEvent) e)
                .findFirst().orElseThrow();
        assertEquals("YangJun", event.getBorrowedPlayerId());
        assertEquals("Dino", event.getAttackTargetPlayerId());
        assertEquals("YangJun", game.getActivePlayer().getId());
    }

    @DisplayName("實戰局面：黃蓋 0 手牌、殺目標指定甄姬自己 → 黃蓋無殺可出，諸葛連弩直接交給甄姬")
    @Test
    public void borrowedSword_targetUser_borrowedPlayerHasNoKill_weaponGoesToUser() {
        Game game = givenLiveState(false, false);

        game.playerPlayCard("Dino", SCQ064.getCardId(), "YangJun", PlayType.ACTIVE.getPlayType());
        List<DomainEvent> events = game.useBorrowedSwordEffect("Dino", "YangJun", "Dino");

        assertTrue(events.stream().anyMatch(e -> e instanceof WeaponUsurpationEvent));
        assertNull(game.getPlayer("YangJun").getEquipmentWeaponCard());
        assertTrue(game.getPlayer("Dino").getHand().getCards().stream().anyMatch(c -> c.getId().equals("ECA066")));
        assertFalse(game.getTopBehavior().stream().anyMatch(b -> b instanceof BorrowedSwordBehavior));
        assertEquals("Dino", game.getActivePlayer().getId());
    }

    @DisplayName("黃蓋攻擊範圍內沒有任何角色（甄姬改裝 +1 馬）→ 出借刀殺人指定黃蓋被拒，借刀殺人留在手上")
    @Test
    public void borrowedSword_borrowedPlayerHasNoLegalAttackTarget_isRejectedAndCardNotConsumed() {
        Game game = givenLiveState(true, true);

        assertTrue(game.getBorrowedSwordAttackTargets(game.getPlayer("YangJun")).isEmpty());
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("Dino", SCQ064.getCardId(), "YangJun", PlayType.ACTIVE.getPlayType()));
        assertTrue(error.getMessage().contains("攻擊範圍內沒有可以被殺的角色"), error.getMessage());

        assertTrue(game.getPlayer("Dino").getHand().getCard(SCQ064.getCardId()).isPresent(), "被拒絕時借刀殺人不可被消耗");
        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals("Dino", game.getActivePlayer().getId());
    }

    @DisplayName("借刀殺人只能對其他角色使用：指定自己被拒，牌不消耗")
    @Test
    public void borrowedSword_cannotTargetSelfAsBorrowedPlayer() {
        Game game = givenLiveState(false, false);
        game.getPlayer("Dino").getEquipment().setWeapon(new RepeatingCrossbowCard(ECA066));

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("Dino", SCQ064.getCardId(), "Dino", PlayType.ACTIVE.getPlayType()));
        assertTrue(game.getPlayer("Dino").getHand().getCard(SCQ064.getCardId()).isPresent());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("殺的目標不能是被借刀的角色本人")
    @Test
    public void borrowedSword_killTargetCannotBeTheBorrowedPlayer() {
        Game game = givenLiveState(false, true);

        game.playerPlayCard("Dino", SCQ064.getCardId(), "YangJun", PlayType.ACTIVE.getPlayType());

        assertThrows(IllegalStateException.class, () -> game.useBorrowedSwordEffect("Dino", "YangJun", "YangJun"));
        assertTrue(game.getTopBehavior().peek() instanceof BorrowedSwordBehavior, "仍可改選合法目標");
        assertNotNull(game.getPlayer("YangJun").getEquipmentWeaponCard());
    }

    @DisplayName("殺的目標不在被借刀角色攻擊範圍內（大喬有的盧）→ 拒絕")
    @Test
    public void borrowedSword_killTargetOutOfRange_isRejected() {
        Game game = givenLiveState(false, true);

        game.playerPlayCard("Dino", SCQ064.getCardId(), "YangJun", PlayType.ACTIVE.getPlayType());

        assertThrows(IllegalStateException.class, () -> game.useBorrowedSwordEffect("Dino", "YangJun", "Tux"));
        assertThrows(IllegalStateException.class, () -> game.useBorrowedSwordEffect("Dino", "YangJun", "Scolley"));
    }
}
