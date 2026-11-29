package com.gaas.threeKingdoms.events;

import com.gaas.threeKingdoms.player.Player;
import lombok.Getter;

@Getter
public class AskDodgeEvent extends DomainEvent {

    private final String playerId;

    /** 訊息寫武將名（玩家看到的是武將，不是帳號 id）；playerId 仍放在 data 給前端判斷是誰要回應。 */
    public AskDodgeEvent(Player player) {
        super("AskDodgeEvent", String.format("請問 %s 要否要出閃", player.getGeneralName()));
        this.playerId = player.getId();
    }
}
