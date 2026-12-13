package com.gaas.threeKingdoms.e2e.scrollcard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.HexMark;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.ShadowHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.YellowFlash;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.GreenDragonCrescentBladeCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.player.Equipment;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 借刀殺人目標檢查（實戰卡住的局面）：
 * 座位 甘寧(player-a) → 甄姬(player-b) → 黃蓋(player-c) → 大喬(player-d)，甄姬的回合。
 * 黃蓋：諸葛連弩(範圍 1) + 爪黃飛電(+1)；甄姬：八卦陣 + 赤兔(-1)；大喬：青龍偃月刀 + 的盧(+1)。
 * 黃蓋攻擊範圍內只有甄姬本人。
 */
public class BorrowedSwordTargetValidationTest extends AbstractBaseIntegrationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @DisplayName("甄姬借黃蓋的刀、殺的目標指定自己 → 200，黃蓋收到對甄姬出殺的要求")
    @Test
    public void borrowedSword_userCanBeTheKillTarget() throws Exception {
        givenLiveState(false);

        mockMvcUtil.playCard(gameId, "player-b", "player-c", SCQ064.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        popAllPlayerMessage();

        mockMvcUtil.useBorrowedSwordEffect(gameId, "player-b", "player-c", "player-b")
                .andExpect(status().isOk());

        JsonNode borrowedSwordEvent = findEvent(websocketUtil.getValue("player-c"), "BorrowedSwordEvent");
        assertNotNull(borrowedSwordEvent, "黃蓋應收到借刀殺人要求出殺");
        assertEquals("player-c", borrowedSwordEvent.get("data").get("borrowedPlayerId").asText());
        assertEquals("player-b", borrowedSwordEvent.get("data").get("attackTargetPlayerId").asText());
        assertEquals("player-c", repository.findById(gameId).get().getActivePlayer().getId());
    }

    @DisplayName("黃蓋攻擊範圍內沒有任何角色（甄姬改裝 +1 馬）→ 出借刀殺人 400，牌不消耗、沒有卡在借刀殺人")
    @Test
    public void borrowedSword_borrowedPlayerWithoutLegalKillTarget_isRejectedUpFront() throws Exception {
        givenLiveState(true);

        mockMvcUtil.playCard(gameId, "player-b", "player-c", SCQ064.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("黃蓋 攻擊範圍內沒有可以被殺的角色，不能成為借刀殺人的目標"));

        Game game = repository.findById(gameId).get();
        assertTrue(game.getPlayer("player-b").getHand().getCard(SCQ064.getCardId()).isPresent(), "借刀殺人不可被消耗");
        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals("player-b", game.getActivePlayer().getId());
        assertNotNull(game.getPlayer("player-c").getEquipmentWeaponCard());
    }

    @DisplayName("殺的目標指定被借刀的黃蓋本人 → 400")
    @Test
    public void borrowedSword_killTargetCannotBeBorrowedPlayer() throws Exception {
        givenLiveState(false);

        mockMvcUtil.playCard(gameId, "player-b", "player-c", SCQ064.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        popAllPlayerMessage();

        mockMvcUtil.useBorrowedSwordEffect(gameId, "player-b", "player-c", "player-c")
                .andExpect(status().isBadRequest());
    }

    private void givenLiveState(boolean dinoHasDefensiveHorse) {
        Player scolley = createPlayer("player-a", 1, General.甘寧, HealthStatus.ALIVE, Role.MONARCH,
                new Peach(BH3029));
        Player dino = createPlayer("player-b", 3, General.甄姬, HealthStatus.ALIVE, Role.TRAITOR,
                new BorrowedSword(SCQ064));
        Player yangJun = createPlayer("player-c", 4, General.黃蓋, HealthStatus.ALIVE, Role.REBEL,
                new Kill(BS8008));
        Player tux = createPlayer("player-d", 3, General.大喬, HealthStatus.ALIVE, Role.REBEL);

        Equipment dinoEquipment = new Equipment();
        dinoEquipment.setArmor(new EightDiagramTactic(EC2067));
        if (dinoHasDefensiveHorse) {
            dinoEquipment.setPlusOne(new ShadowHorse(ES5018));
        } else {
            dinoEquipment.setMinusOne(new RedRabbitHorse(EH5044));
        }
        dino.setEquipment(dinoEquipment);

        Equipment yangJunEquipment = new Equipment();
        yangJunEquipment.setWeapon(new RepeatingCrossbowCard(ECA066));
        yangJunEquipment.setPlusOne(new YellowFlash(EHK052));
        yangJun.setEquipment(yangJunEquipment);

        Equipment tuxEquipment = new Equipment();
        tuxEquipment.setWeapon(new GreenDragonCrescentBladeCard(ES5005));
        tuxEquipment.setPlusOne(new HexMark(EC5070));
        tux.setEquipment(tuxEquipment);

        List<Player> players = new ArrayList<>(Arrays.asList(scolley, dino, yangJun, tux));
        Game game = initGame(gameId, players, dino);
        repository.save(game);
    }

    private JsonNode findEvent(String json, String eventName) throws Exception {
        for (JsonNode event : objectMapper.readTree(json).get("events")) {
            if (eventName.equals(event.get("event").asText())) {
                return event;
            }
        }
        return null;
    }

    private void popAllPlayerMessage() {
        websocketUtil.getValue("player-a");
        websocketUtil.getValue("player-b");
        websocketUtil.getValue("player-c");
        websocketUtil.getValue("player-d");
    }
}
