package com.gaas.threeKingdoms.events;

import com.gaas.threeKingdoms.player.Player;
import lombok.Getter;

@Getter
public class AskKillEvent extends DomainEvent {

    private final String playerId;

    /** 訊息寫武將名（玩家看到的是武將，不是帳號 id）；playerId 仍放在 data 給前端判斷是誰要回應。 */
    public AskKillEvent(Player player) {
        super("AskKillEvent", String.format("請問 %s 要否要出殺", player.getGeneralName()));
        this.playerId = player.getId();
    }
}
