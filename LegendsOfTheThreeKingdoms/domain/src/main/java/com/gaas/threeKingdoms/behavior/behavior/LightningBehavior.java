package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.LightningTransferredEvent;
import com.gaas.threeKingdoms.events.PlayCardEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.scrollcard.ScrollCard;
import com.gaas.threeKingdoms.player.Player;

import java.util.ArrayList;
import java.util.List;

public class LightningBehavior extends Behavior {

    public LightningBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, false, true, false);
    }

    @Override
    public List<DomainEvent> playerAction() {
        List<DomainEvent> events = new ArrayList<>();
        String currentReactionPlayerId = currentReactionPlayer.getId();
        playerPlayDelayScrollCardNotUpdateActivePlayer(behaviorPlayer, cardId);
        currentReactionPlayer.addDelayScrollCard((ScrollCard) card);
        events.add(new PlayCardEvent(
                "出牌",
                behaviorPlayer.getId(),
                currentReactionPlayerId,
                cardId,
                playType));
        events.add(new LightningTransferredEvent(
                behaviorPlayer.getId(),
                currentReactionPlayerId,
                // 出閃電是放進自己的判定區（沿用 LightningTransferredEvent 讓前端把牌畫進判定區），不是「轉移」
                cardId, String.format("%s 將 閃電 放入自己的判定區", behaviorPlayer.getGeneralName())));
        events.add(game.getGameStatusEvent("發動閃電"));
        return events;
    }
}