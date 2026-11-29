package com.gaas.threeKingdoms.events;

import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;

import java.util.Collections;
import java.util.List;

public class PlayerEvent extends DomainEvent {

    private String id;
    private String generalId;
    private String roleId;
    private int hp;
    private String healthStatus;
    private HandEvent hand;
    private List<String> equipments;
    private List<DelayScrollEvent> delayScrolls;

    public PlayerEvent(String id, String generalId, String roleId, int hp, HandEvent hand, List<String> equipments, List<DelayScrollEvent> delayScrolls) {
        this(id, generalId, roleId, hp, HealthStatus.ALIVE, hand, equipments, delayScrolls);
    }

    public PlayerEvent(String id, String generalId, String roleId, int hp, HealthStatus healthStatus, HandEvent hand, List<String> equipments, List<DelayScrollEvent> delayScrolls) {
        super("PlayerEvent", "玩家資訊");
        this.id = id;
        this.generalId = generalId;
        this.roleId = roleId;
        this.hp = hp;
        this.healthStatus = nameOf(healthStatus);
        this.hand = hand;
        this.equipments = equipments;
        this.delayScrolls = delayScrolls;
    }

    public PlayerEvent(Player player) {
        super("PlayerEvent", "玩家資訊");
        this.id = player.getId();
        this.generalId = player.getGeneralCard().getGeneralId();
        this.roleId = player.getRoleCard().getRole().getRoleName();
        this.hp = player.getHP();
        this.healthStatus = nameOf(player.getHealthStatus());
        this.hand = new HandEvent(player);
        this.equipments = player.getEquipment().getAllEquipmentCardIds();
        this.delayScrolls = player.getDelayScrollCards().stream().map(DelayScrollEvent::of).toList();
    }

    public String getId() {
        return id;
    }

    public String getGeneralId() {
        return generalId;
    }

    public String getRoleId() {
        return roleId;
    }

    public int getHp() {
        return hp;
    }

    /** ALIVE / DYING / DEATH（{@link HealthStatus#name()}）；未設定時視為 ALIVE。 */
    public String getHealthStatus() {
        return healthStatus;
    }

    public HandEvent getHand() {
        return hand;
    }

    public List<String> getEquipments() {
        return equipments;
    }

    public List<DelayScrollEvent> getDelayScrolls() {
        return delayScrolls;
    }

    private static String nameOf(HealthStatus healthStatus) {
        return (healthStatus == null ? HealthStatus.ALIVE : healthStatus).name();
    }
}
