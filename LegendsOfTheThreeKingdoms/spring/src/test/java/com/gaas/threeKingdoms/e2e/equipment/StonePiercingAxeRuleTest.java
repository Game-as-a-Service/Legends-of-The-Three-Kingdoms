package com.gaas.threeKingdoms.e2e.equipment;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.WaitingJianXiongResponseBehavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingStonePiercingAxeResponseBehavior;
import com.gaas.threeKingdoms.e2e.testcontainer.test.AbstractBaseIntegrationTest;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.StonePiercingAxeCard;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static com.gaas.threeKingdoms.e2e.MockUtil.initGame;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 貫石斧（HTTP + MongoDB reload）：
 *   - 棄置的兩張牌不能含貫石斧本身 → 400
 *   - 強制命中後受傷技能（奸雄 / 反饋）在下一個請求可正常結算
 */
public class StonePiercingAxeRuleTest extends AbstractBaseIntegrationTest {

    /** A=甘寧（貫石斧 + 殺/桃/桃/閃），B=指定武將（閃），C/D=甘寧。A 出殺 → B 出閃 → 停在貫石斧詢問。 */
    private void givenKillDodgedByB(General playerBGeneral) throws Exception {
        Player playerA = createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH,
                new Kill(BS8008), new Peach(BH3029), new Peach(BH4030), new Dodge(BHK039));
        playerA.getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        Player playerB = createPlayer("player-b", 4, playerBGeneral, HealthStatus.ALIVE, Role.TRAITOR,
                new Dodge(BH2028));
        Player playerC = createPlayer("player-c", 4, General.甘寧, HealthStatus.ALIVE, Role.REBEL);
        Player playerD = createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        Game game = initGame(gameId, Arrays.asList(playerA, playerB, playerC, playerD), playerA);
        repository.save(game);

        mockMvcUtil.playCard(gameId, "player-a", "player-b", BS8008.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        mockMvcUtil.playCard(gameId, "player-b", "player-a", BH2028.getCardId(), PlayType.ACTIVE.getPlayType())
                .andExpect(status().isOk());
        websocketUtil.popAllPlayerMessage();
    }

    @DisplayName("棄牌含貫石斧本身 → 400，B 不扣血、A 仍裝備貫石斧、仍等待貫石斧回應")
    @Test
    public void discardIncludesAxeItself_returns400() throws Exception {
        givenKillDodgedByB(General.甘寧);

        mockMvcUtil.useStonePiercingAxeEffect(gameId, "player-a", "DISCARD_TWO",
                        List.of(BH3029.getCardId(), ED5083.getCardId()))
                .andExpect(status().isBadRequest());

        Game saved = repository.findById(gameId).orElseThrow();
        assertEquals(4, saved.getPlayer("player-b").getHP());
        assertInstanceOf(StonePiercingAxeCard.class, saved.getPlayer("player-a").getEquipmentWeaponCard());
        assertEquals(3, saved.getPlayer("player-a").getHandSize());
        assertInstanceOf(WaitingStonePiercingAxeResponseBehavior.class, saved.peekTopBehavior());
    }

    @DisplayName("強制命中曹操 → 下一請求發動奸雄，曹操獲得殺，stack 清空")
    @Test
    public void forceHitCaoCao_thenJianXiongAcceptInNextRequest() throws Exception {
        givenKillDodgedByB(General.曹操);

        mockMvcUtil.useStonePiercingAxeEffect(gameId, "player-a", "DISCARD_TWO",
                        List.of(BH3029.getCardId(), BH4030.getCardId()))
                .andExpect(status().isOk());

        Game afterHit = repository.findById(gameId).orElseThrow();
        assertEquals(3, afterHit.getPlayer("player-b").getHP());
        assertInstanceOf(WaitingJianXiongResponseBehavior.class, afterHit.peekTopBehavior());
        assertEquals(1, afterHit.getTopBehavior().size());
        assertEquals("player-b", afterHit.getCurrentRound().getActivePlayer().getId());

        mockMvcUtil.useJianXiongEffect(gameId, "player-b", "ACCEPT").andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertTrue(saved.getPlayer("player-b").getHand().getCard(BS8008.getCardId()).isPresent(),
                "曹操應獲得造成傷害的殺");
        assertTrue(saved.getTopBehavior().isEmpty());
        assertEquals("player-a", saved.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("強制命中司馬懿 → 下一請求發動反饋取走 A 的貫石斧，stack 清空")
    @Test
    public void forceHitSimaYi_thenFanKuiAcceptInNextRequest() throws Exception {
        givenKillDodgedByB(General.司馬懿);

        mockMvcUtil.useStonePiercingAxeEffect(gameId, "player-a", "DISCARD_TWO",
                        List.of(BH3029.getCardId(), BH4030.getCardId()))
                .andExpect(status().isOk());

        Game afterHit = repository.findById(gameId).orElseThrow();
        assertEquals(3, afterHit.getPlayer("player-b").getHP());
        assertInstanceOf(WaitingSkillEffectBehavior.class, afterHit.peekTopBehavior());
        assertEquals(1, afterHit.getTopBehavior().size());

        mockMvcUtil.useSkillEffect(gameId, "player-b", "反饋", "ACCEPT", List.of(ED5083.getCardId()), null)
                .andExpect(status().isOk());

        Game saved = repository.findById(gameId).orElseThrow();
        assertTrue(saved.getPlayer("player-b").getHand().getCard(ED5083.getCardId()).isPresent(),
                "司馬懿應反饋取得貫石斧");
        assertNull(saved.getPlayer("player-a").getEquipmentWeaponCard());
        assertTrue(saved.getTopBehavior().isEmpty());
        assertEquals("player-a", saved.getCurrentRound().getActivePlayer().getId());
    }
}
