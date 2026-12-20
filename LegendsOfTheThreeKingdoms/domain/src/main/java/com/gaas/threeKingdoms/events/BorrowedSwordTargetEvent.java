package com.gaas.threeKingdoms.events;

import com.gaas.threeKingdoms.player.Player;
import lombok.Getter;

/**
 * 借刀殺人指定殺的目標時廣播：在詢問無懈可擊之前，讓所有人知道 A 要 B 對誰出殺。
 */
@Getter
public class BorrowedSwordTargetEvent extends DomainEvent {

    private final String cardId;
    private final String playerId;
    private final String borrowedPlayerId;
    private final String attackTargetPlayerId;

    public BorrowedSwordTargetEvent(String cardId, Player player, Player borrowedPlayer, Player attackTargetPlayer) {
        super("BorrowedSwordTargetEvent", String.format("借刀殺人：%s 令 %s 對 %s 出殺",
                player.getGeneralName(), borrowedPlayer.getGeneralName(), attackTargetPlayer.getGeneralName()));
        this.cardId = cardId;
        this.playerId = player.getId();
        this.borrowedPlayerId = borrowedPlayer.getId();
        this.attackTargetPlayerId = attackTargetPlayer.getId();
    }
}
