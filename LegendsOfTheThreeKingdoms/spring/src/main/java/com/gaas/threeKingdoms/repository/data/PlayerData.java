package com.gaas.threeKingdoms.repository.data;

import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.ScrollCard;
import com.gaas.threeKingdoms.player.BloodCard;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;
import java.util.stream.Collectors;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlayerData {

    private HandData hand;
    private String id;
    private RoleCardData role;
    private GeneralCardData general;
    private BloodCardData blood;
    private String healthStatus;
    private EquipmentData equipment;
    private List<String> delayScrolls;

    public static PlayerData fromDomain(com.gaas.threeKingdoms.player.Player player) {
        if (player == null) {
            return null;
        }

        HealthStatus healthStatus = player.getHealthStatus();
        return PlayerData.builder()
                .hand(HandData.fromDomain(player.getHand()))
                .id(player.getId())
                .role(RoleCardData.fromDomain(player.getRoleCard()))
                .general(GeneralCardData.fromDomain(player.getGeneralCard()))
                .blood(BloodCardData.fromDomain(player.getBloodCard()))
                .healthStatus(healthStatus == null ? null : player.getHealthStatus().name())
                .equipment(EquipmentData.fromDomain(player.getEquipment()))
                .delayScrolls(player.getDelayScrollCardIds())
                .build();
    }

    public Player toDomain() {
        Player player = new Player();
        player.setHand(this.hand.toDomain());
        player.setId(this.id);
        player.setRoleCard(this.role.toDomain());
        player.setGeneralCard(general == null ? null : general.toDomain());
        player.setBloodCard(blood == null ? null : blood.toDomain());
        player.setHealthStatus(healthStatus == null ? null : HealthStatus.valueOf(this.healthStatus));
        player.setEquipment(this.equipment.toDomain());
        Stack<ScrollCard> delayScrolls = new Stack<>();
        for (String delayScroll : this.delayScrolls) {
            delayScrolls.push(restoreDelayScroll(delayScroll));
        }
        player.setDelayScrollCards(delayScrolls);
        return player;
    }

    /**
     * 判定區只存卡牌 id。一般情況 id 對應的就是延時錦囊（樂不思蜀 / 閃電）；
     * 但國色（大喬）會把「方塊的任意牌」當樂不思蜀放進判定區，id 對應的是原本的殺 / 閃 / 裝備，
     * 也可能是順手牽羊、決鬥等非延時錦囊。只看「是不是 ScrollCard」會把後者還原成原本的錦囊，
     * 判定區就出現不能判定的牌：之後幾乎每個請求都被 DelayScrollEvent 拒絕，樂不思蜀也不會判定、牌直接消失。
     * 判定區裡不是延時錦囊的，只可能是轉化來的樂不思蜀 → 包回 Contentment。
     */
    private static ScrollCard restoreDelayScroll(String cardId) {
        HandCard card = PlayCard.findById(cardId);
        if (card instanceof ScrollCard scrollCard && scrollCard.isDelayScroll()) {
            return scrollCard;
        }
        return new Contentment(PlayCard.valueOf(cardId));
    }

}