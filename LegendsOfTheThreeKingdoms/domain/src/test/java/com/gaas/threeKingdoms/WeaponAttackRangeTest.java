package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 標準版武器攻擊範圍：
 * 諸葛連弩 1、青釭劍 2、雌雄雙股劍 2、青龍偃月刀 3、丈八蛇矛 3、貫石斧 3、方天畫戟 4、麒麟弓 5。
 */
public class WeaponAttackRangeTest {

    static Stream<Arguments> standardWeaponRanges() {
        return Stream.of(
                Arguments.of("諸葛連弩", new RepeatingCrossbowCard(ECA066), 1),
                Arguments.of("青釭劍", new BlackPommelCard(ES6019), 2),
                Arguments.of("雌雄雙股劍", new YinYangSwordsCard(ES2002), 2),
                Arguments.of("青龍偃月刀", new GreenDragonCrescentBladeCard(ES5005), 3),
                Arguments.of("丈八蛇矛", new EighteenSpanViperSpearCard(ESQ025), 3),
                Arguments.of("貫石斧", new StonePiercingAxeCard(ED5083), 3),
                Arguments.of("方天畫戟", new HeavenlyDoubleHalberdCard(EDQ103), 4),
                Arguments.of("麒麟弓", new QilinBowCard(EH5031), 5)
        );
    }

    @DisplayName("""
            Given
            14 名甘寧圍成一圈，A 裝備某武器（無馬）

            When
            計算 A 的攻擊範圍

            Then
            攻擊範圍 = 標準版牌面範圍；距離 = 範圍的角色在範圍內，距離 = 範圍 + 1 的角色不在範圍內
            """)
    @ParameterizedTest(name = "{0} 攻擊範圍 {2}")
    @MethodSource("standardWeaponRanges")
    public void givenWeaponEquipped_ThenAttackRangeMatchesStandard(String name, WeaponCard weapon, int expectedRange) {
        Game game = initGameWith14Players();
        Player playerA = game.getPlayer("player-0");
        playerA.getEquipment().setWeapon(weapon);

        assertEquals(expectedRange, playerA.judgeAttackDistance());
        assertTrue(game.isInAttackRange(playerA, game.getPlayer("player-" + expectedRange)));
        assertFalse(game.isInAttackRange(playerA, game.getPlayer("player-" + (expectedRange + 1))));
    }

    @DisplayName("""
            Given
            14 名甘寧圍成一圈，A 裝備某武器與 -1 馬（赤兔）

            When
            計算 A 的攻擊範圍

            Then
            攻擊範圍 = 標準版牌面範圍 + 1
            """)
    @ParameterizedTest(name = "{0} + 赤兔 攻擊範圍 {2}+1")
    @MethodSource("standardWeaponRanges")
    public void givenWeaponAndMinusOneHorse_ThenAttackRangeIsStandardPlusOne(String name, WeaponCard weapon, int expectedRange) {
        Game game = initGameWith14Players();
        Player playerA = game.getPlayer("player-0");
        playerA.getEquipment().setWeapon(weapon);
        playerA.getEquipment().setMinusOne(new RedRabbitHorse(EH5044));

        assertEquals(expectedRange + 1, playerA.judgeAttackDistance());
        assertTrue(game.isInAttackRange(playerA, game.getPlayer("player-" + (expectedRange + 1))));
        assertFalse(game.isInAttackRange(playerA, game.getPlayer("player-" + (expectedRange + 2))));
    }

    @DisplayName("無武器無馬時攻擊範圍為 1")
    @org.junit.jupiter.api.Test
    public void givenNoWeapon_ThenAttackRangeIsOne() {
        Game game = initGameWith14Players();
        Player playerA = game.getPlayer("player-0");

        assertEquals(1, playerA.judgeAttackDistance());
        assertTrue(game.isInAttackRange(playerA, game.getPlayer("player-1")));
        assertFalse(game.isInAttackRange(playerA, game.getPlayer("player-2")));
    }

    private Game initGameWith14Players() {
        Game game = new Game();
        game.initDeck();
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            players.add(PlayerBuilder.construct()
                    .withId("player-" + i)
                    .withBloodCard(new BloodCard(4))
                    .withHand(new Hand())
                    .withGeneralCard(new GeneralCard(General.甘寧))
                    .withHealthStatus(HealthStatus.ALIVE)
                    .withEquipment(new Equipment())
                    .withRoleCard(new RoleCard(i == 0 ? Role.MONARCH : Role.TRAITOR))
                    .build());
        }
        game.setPlayers(players);
        return game;
    }
}
