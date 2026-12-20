package com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard;

import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard;
import com.gaas.threeKingdoms.player.Player;

public abstract class WeaponCard extends EquipmentCard {
    /** 武器牌面上的攻擊範圍（標準版：連弩 1、青釭/雌雄 2、青龍/丈八/貫石 3、方天 4、麒麟 5） */
    protected int weaponDistance;

    public WeaponCard(PlayCard playCard, int weaponDistance) {
        super(playCard);
        this.weaponDistance = weaponDistance;
    }

    @Override
    public void effect(Player player) {
        player.getEquipment().setWeapon(this);
    }

    public int getWeaponDistance() {
        return weaponDistance;
    }

}
