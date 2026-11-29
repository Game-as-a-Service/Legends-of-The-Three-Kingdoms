package com.gaas.threeKingdoms.events;


import com.gaas.threeKingdoms.player.Player;
import lombok.Getter;

@Getter
public class BorrowedSwordEvent extends DomainEvent {

    private final String cardId;
    private final String borrowedPlayerId;
    private final String attackTargetPlayerId;

    public BorrowedSwordEvent(String cardId, Player borrowedPlayer, Player attackTargetPlayer) {
        super("BorrowedSwordEvent", String.format("要求 %s 對 %s 出殺",
                borrowedPlayer.getGeneralName(), attackTargetPlayer.getGeneralName()));
        this.borrowedPlayerId = borrowedPlayer.getId();
        this.attackTargetPlayerId = attackTargetPlayer.getId();
        this.cardId = cardId;
    }
}
