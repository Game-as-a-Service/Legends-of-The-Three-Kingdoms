package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.PlayCardEvent;
import com.gaas.threeKingdoms.events.SomethingForNothingEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Stage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TARGET_PLAYER_IDS;
import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TRIGGER_PLAYER_ID;

public class SomethingForNothingBehavior extends Behavior {

    public SomethingForNothingBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, true, true, false);
    }

    @Override
    public List<DomainEvent> playerAction() {
        playerPlayCardNotUpdateActivePlayer(behaviorPlayer, cardId);
        PlayCardEvent playCardEvent = new PlayCardEvent(
                "出牌",
                behaviorPlayer.getId(),
                behaviorPlayer.getId(),
                cardId,
                playType);

        List<DomainEvent> domainEvents = new ArrayList<>();
        domainEvents.add(playCardEvent);

        if (game.doesAnyPlayerHaveWard(behaviorPlayer.getId())) {

            game.getCurrentRound().setStage(Stage.Wait_Accept_Ward_Effect);
            setIsOneRound(false);

            Behavior wardBehavior = new WardBehavior(
                    game,
                    null,
                    game.whichPlayersHaveWard(behaviorPlayer.getId()).stream().map(Player::getId).collect(Collectors.toList()),
                    null,
                    cardId,
                    PlayType.INACTIVE.getPlayType(),
                    card,
                    true
            );
            wardBehavior.putParam(WARD_TRIGGER_PLAYER_ID, behaviorPlayer.getId());
            wardBehavior.putParam(WARD_TARGET_PLAYER_IDS, List.of(behaviorPlayer.getId()));

            game.updateTopBehavior(wardBehavior);
            domainEvents.addAll(wardBehavior.playerAction());
        } else {
            domainEvents.addAll(doBehaviorAction());
        }
        domainEvents.add(game.getGameStatusEvent(""));
        return domainEvents;
    }

    @Override
    public List<DomainEvent> doBehaviorAction() {
        List<DomainEvent> domainEvents = new ArrayList<>();
        domainEvents.add(new SomethingForNothingEvent(behaviorPlayer.getId()));
        // 無中生有固定摸 2 張；不可用 2 參數版（那是摸牌階段張數，會吃到英姿 +1／裸衣 -1）
        domainEvents.add(game.drawCardToPlayer(behaviorPlayer, false, 2));
        isOneRound = true;
        return domainEvents;
    }

    @Override
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        return Collections.emptyList();
    }

}
