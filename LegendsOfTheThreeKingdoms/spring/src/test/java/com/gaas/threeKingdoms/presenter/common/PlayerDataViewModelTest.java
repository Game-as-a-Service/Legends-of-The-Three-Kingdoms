package com.gaas.threeKingdoms.presenter.common;

import com.gaas.threeKingdoms.events.PlayerEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.e2e.MockUtil.createPlayer;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 座位資料帶存活狀態（ALIVE / DYING / DEATH）；標準版陣亡角色亮出身分，其他人的身分照舊遮蔽（主公除外）。
 */
public class PlayerDataViewModelTest {

    private List<PlayerDataViewModel> seats() {
        Player dead = createPlayer("player-b", 4, General.甘寧, HealthStatus.ALIVE, Role.MINISTER);
        dead.damage(4);
        dead.setHealthStatus(HealthStatus.DEATH);
        Player dying = createPlayer("player-c", 1, General.甘寧, HealthStatus.ALIVE, Role.REBEL);
        dying.damage(1); // hp 0 → DYING
        return List.of(
                new PlayerDataViewModel(new PlayerEvent(createPlayer("player-a", 4, General.甘寧, HealthStatus.ALIVE, Role.MONARCH))),
                new PlayerDataViewModel(new PlayerEvent(dead)),
                new PlayerDataViewModel(new PlayerEvent(dying)),
                new PlayerDataViewModel(new PlayerEvent(createPlayer("player-d", 4, General.甘寧, HealthStatus.ALIVE, Role.TRAITOR))));
    }

    private Map<String, PlayerDataViewModel> viewFor(String viewerId) {
        return PlayerDataViewModel.hiddenOtherPlayerRoleInformation(seats(), viewerId).stream()
                .collect(Collectors.toMap(PlayerDataViewModel::getId, Function.identity()));
    }

    @DisplayName("每個座位帶 healthStatus：陣亡 DEATH、瀕死 DYING（hp 同為 0 也分得出來）、其餘 ALIVE")
    @Test
    public void seatsCarryHealthStatus() {
        Map<String, PlayerDataViewModel> view = viewFor("player-a");

        assertEquals("ALIVE", view.get("player-a").getHealthStatus());
        assertEquals("DEATH", view.get("player-b").getHealthStatus());
        assertEquals(0, view.get("player-b").getHp());
        assertEquals("DYING", view.get("player-c").getHealthStatus());
        assertEquals(0, view.get("player-c").getHp());
        assertEquals("ALIVE", view.get("player-d").getHealthStatus());
    }

    @DisplayName("陣亡角色的身分對所有人公開；瀕死與存活的非主公角色照舊遮蔽")
    @Test
    public void deadSeatRoleRevealedToEveryone() {
        for (String viewer : List.of("player-a", "player-c", "player-d")) {
            Map<String, PlayerDataViewModel> view = viewFor(viewer);
            assertEquals(Role.MINISTER.getRoleName(), view.get("player-b").getRoleId(), viewer);
            assertEquals(Role.MONARCH.getRoleName(), view.get("player-a").getRoleId(), viewer);
        }

        Map<String, PlayerDataViewModel> viewOfA = viewFor("player-a");
        assertEquals("", viewOfA.get("player-c").getRoleId());
        assertEquals("", viewOfA.get("player-d").getRoleId());

        // 自己的身分本來就看得到
        assertEquals(Role.REBEL.getRoleName(), viewFor("player-c").get("player-c").getRoleId());
    }

    @DisplayName("deepCopy 保留 healthStatus")
    @Test
    public void deepCopyKeepsHealthStatus() {
        PlayerDataViewModel dead = seats().get(1);
        assertEquals("DEATH", PlayerDataViewModel.deepCopy(dead).getHealthStatus());
    }
}
