package com.gaas.threeKingdoms.data;

import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.ShadowHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.repository.data.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.generalcard.General.曹操;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlayerDataTest {

    @Test
    public void testPlayerDataToDomainConversion() {
        // Arrange
        HandData handData = new HandData(Arrays.asList("BS8008", "BH4030"));
        RoleCardData roleCardData = new RoleCardData("MINISTER");
        GeneralCardData generalCardData = new GeneralCardData("SHU001", "劉備", 4);
        BloodCardData bloodCardData = new BloodCardData(4, 4);
        EquipmentData equipmentData = EquipmentData.builder()
                .plusOneCardId("ES5018")
                .minusOneCardId("EH5044")
                .armorCardId("ES2015")
                .weaponCardId("EH5031")
                .build();

        PlayerData playerData = PlayerData.builder()
                .hand(handData)
                .id("player1")
                .role(roleCardData)
                .general(generalCardData)
                .blood(bloodCardData)
                .healthStatus("ALIVE")
                .equipment(equipmentData)
                .delayScrolls(List.of("SC6071"))
                .build();

        // Act
        Player player = playerData.toDomain();

        // Assert
        assertEquals("player1", player.getId());
        assertEquals(2, player.getHand().getCards().size());
        assertEquals("BS8008", player.getHand().getCards().get(0).getId());
        assertEquals("MINISTER", player.getRoleCard().getRole().name());
        assertEquals("SHU001", player.getGeneralCard().getGeneralId());
        assertEquals(4, player.getGeneralCard().getHealthPoint());
        assertEquals(4, player.getBloodCard().getMaxHp());
        assertEquals(4, player.getBloodCard().getHp());
        assertEquals(HealthStatus.ALIVE, player.getHealthStatus());
        assertEquals("ES5018", player.getEquipment().getPlusOne().getId());
        assertEquals(1, player.getDelayScrollCards().size());
        assertEquals("SC6071", player.getDelayScrollCards().get(0).getId());
    }

    @Test
    public void testPlayerDataFromDomainConversion() {
        // Arrange
        Hand hand = new Hand(Arrays.asList(new Kill(BS9009), new Peach(BH7033)));
        RoleCard roleCard = new RoleCard(Role.TRAITOR);
        GeneralCard generalCard = new GeneralCard(曹操);
        BloodCard bloodCard = new BloodCard(3);
        Equipment equipment = new Equipment();
        equipment.setPlusOne(new ShadowHorse(ES5018));
        equipment.setMinusOne(new RedRabbitHorse(BH3029));
        equipment.setArmor(new EightDiagramTactic(ES2015));
        equipment.setWeapon(new QilinBowCard(EH5031));

        Player player = new Player(hand, "player2", roleCard, generalCard, bloodCard, HealthStatus.DYING, equipment);

        player.addDelayScrollCard(new Contentment(SC6071));

        // Act
        PlayerData playerData = PlayerData.fromDomain(player);

        // Assert
        assertEquals("player2", playerData.getId());
        assertEquals(2, playerData.getHand().getCards().size());
        assertTrue(playerData.getHand().getCards().contains("BS9009"));
        assertEquals("TRAITOR", playerData.getRole().getRoleName());
        assertEquals("WEI001", playerData.getGeneral().getGeneralId());
        assertEquals(曹操.healthPoint, playerData.getGeneral().getHealthPoint());
        assertEquals(3, playerData.getBlood().getMaxHp());
        assertEquals(3, playerData.getBlood().getHp());
        assertEquals("DYING", playerData.getHealthStatus());
        assertEquals("ES5018", playerData.getEquipment().getPlusOneCardId());
        assertEquals(1, playerData.getDelayScrolls().size());
        assertEquals("SC6071", playerData.getDelayScrolls().get(0));

    }

    @DisplayName("國色把方塊牌（順手牽羊、殺、裝備…）當樂不思蜀放進判定區：存檔再讀回來，仍然是樂不思蜀")
    @ParameterizedTest
    @EnumSource(value = PlayCard.class, names = {"SD3081", "SD4082", "BD7085", "BD2080", "EDK104"})
    public void convertedContentmentSurvivesReload(PlayCard diamondCard) {
        Player player = new Player(new Hand(Arrays.asList(new Kill(BS9009))), "player-b", new RoleCard(Role.REBEL),
                new GeneralCard(曹操), new BloodCard(4), HealthStatus.ALIVE, new Equipment());
        player.addDelayScrollCard(new Contentment(diamondCard));

        Player reloaded = PlayerData.fromDomain(player).toDomain();

        assertEquals(List.of(diamondCard.getCardId()), reloaded.getDelayScrollCardIds());
        assertTrue(reloaded.getDelayScrollCards().get(0) instanceof Contentment,
                "判定區的 " + diamondCard.getCardId() + " 變成了 " + reloaded.getDelayScrollCards().get(0).getClass().getSimpleName());
        assertTrue(reloaded.hasAnyContentmentCard());
    }

    @DisplayName("判定區真正的閃電：存檔再讀回來仍然是閃電")
    @Test
    public void lightningSurvivesReload() {
        Player player = new Player(new Hand(Arrays.asList(new Kill(BS9009))), "player-b", new RoleCard(Role.REBEL),
                new GeneralCard(曹操), new BloodCard(4), HealthStatus.ALIVE, new Equipment());
        player.addDelayScrollCard(new Lightning(SSA014));

        assertTrue(PlayerData.fromDomain(player).toDomain().getDelayScrollCards().get(0) instanceof Lightning);
    }
}
