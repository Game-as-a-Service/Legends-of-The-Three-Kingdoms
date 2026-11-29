package com.gaas.threeKingdoms.presenter.common;

import com.gaas.threeKingdoms.events.DomainEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.gaas.threeKingdoms.events.HandEvent;
import com.gaas.threeKingdoms.events.PlayerEvent;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.rolecard.Role;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlayerDataViewModel {
    private String id;
    private String generalId;
    private String roleId;
    private int hp;
    /** ALIVE / DYING / DEATH。DYING 與 DEATH 的 hp 都可能是 0，前端要靠這個欄位分辨瀕死與陣亡。 */
    private String healthStatus;
    private HandEvent hand;
    private List<String> equipments;
    private List<DelayScrollViewModel> delayScrolls;

    public PlayerDataViewModel(PlayerEvent playerEvent) {
        this.id = playerEvent.getId();
        this.generalId = playerEvent.getGeneralId();
        this.roleId = playerEvent.getRoleId();
        this.hp = playerEvent.getHp();
        this.healthStatus = playerEvent.getHealthStatus();
        this.hand = playerEvent.getHand();
        this.equipments = playerEvent.getEquipments();
        this.delayScrolls = playerEvent.getDelayScrolls().stream().map(DelayScrollViewModel::new).toList();
    }

    public static PlayerDataViewModel deepCopy(PlayerDataViewModel p) {
        return new PlayerDataViewModel(p.getId(), p.getGeneralId(), p.getRoleId(), p.getHp(), p.getHealthStatus(), HandEvent.deepCopy(p.getHand()), new ArrayList<>(p.getEquipments()), new ArrayList<>(p.getDelayScrolls()));
    }

    public static List<PlayerDataViewModel> hiddenOtherPlayerRoleInformation(List<PlayerDataViewModel> viewModels, String targetPlayerId) {
        List<PlayerDataViewModel> playerDataViewModels = new ArrayList<>();

        for (PlayerDataViewModel viewModel : viewModels) {
            playerDataViewModels.add(PlayerDataViewModel.deepCopy(viewModel));
        }

        for (int i = 0; i < playerDataViewModels.size(); i++) {
            PlayerDataViewModel viewModel = playerDataViewModels.get(i);
            int size = viewModel.getHand().getSize();
            if (isNotTargetPlayer(targetPlayerId, viewModel)) {
                // 標準版：角色陣亡時亮出身分，所有人都看得到
                if (isNotMonarch(viewModel) && !isDead(viewModel)) {
                    viewModel.setRoleId("");
                }
                viewModel.setHand(new HandEvent(size, new ArrayList<>()));
            }
        }
        return playerDataViewModels;
    }

    public static boolean isNotTargetPlayer(String playerId, PlayerDataViewModel viewModel) {
        return !viewModel.getId().equals(playerId);
    }

    public static boolean isNotMonarch(PlayerDataViewModel viewModel) {
        return !viewModel.getRoleId().equals(Role.MONARCH.getRoleName());
    }

    public static boolean isDead(PlayerDataViewModel viewModel) {
        return HealthStatus.DEATH.name().equals(viewModel.getHealthStatus());
    }

    public static boolean isMonarch(PlayerDataViewModel viewModel) {
        return viewModel.getRoleId().equals(Role.MONARCH.getRoleName());
    }

    public static boolean isCurrentRoundPlayer(PlayerDataViewModel viewModel, String currentRoundPlayerId) {
        return viewModel.getId().equals(currentRoundPlayerId);
    }

}