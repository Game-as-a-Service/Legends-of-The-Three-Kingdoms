package com.gaas.threeKingdoms.events;


import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.player.Player;
import lombok.Getter;

@Getter
public class WeaponUsurpationEvent extends DomainEvent{

    private final String givenWeaponPlayerId;
    private final String takenWeaponPlayerId;
    private final String weaponCardId;

    public WeaponUsurpationEvent(Player givenWeaponPlayer, Player takenWeaponPlayer, String weaponCardId) {
        super("WeaponUsurpationEvent", String.format("玩家 %s 搶奪了 玩家 %s 的 %s",
                takenWeaponPlayer.getGeneralName(), givenWeaponPlayer.getGeneralName(), PlayCard.getCardName(weaponCardId)));
        this.givenWeaponPlayerId = givenWeaponPlayer.getId();
        this.takenWeaponPlayerId = takenWeaponPlayer.getId();
        this.weaponCardId = weaponCardId;
    }
}
