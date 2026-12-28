package com.gaas.threeKingdoms.behavior.handler;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.PlayCardBehaviorHandler;
import com.gaas.threeKingdoms.behavior.behavior.SnatchBehavior;
import com.gaas.threeKingdoms.exception.DistanceErrorException;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Snatch;
import com.gaas.threeKingdoms.player.Player;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

public class SnatchBehaviorHandler extends PlayCardBehaviorHandler {
    public SnatchBehaviorHandler(PlayCardBehaviorHandler next, Game game) {
        super(next, game);
    }

    @Override
    protected boolean match(String playerId, String cardId, List<String> targetPlayerId, String playType) {
        Player player = getPlayer(playerId);
        Optional<HandCard> card = getCard(cardId, player);
        return card.filter(handCard -> handCard instanceof Snatch).isPresent();
    }

    @Override
    protected Behavior doHandle(String playerId, String cardId, List<String> targetPlayerIdList, String playType) {
        Player player = game.getPlayer(playerId);
        Player currentReactionPlayer = game.getPlayer(targetPlayerIdList.get(0));
        // 目標必須存活（陣亡者已離開座位表，但 getPlayer 仍查得到）
        game.requireAliveTarget(currentReactionPlayer);

        // 順手牽羊的目標為「其他角色」（mirror DuelBehaviorHandler）
        if (playerId.equals(currentReactionPlayer.getId())) {
            throw new IllegalArgumentException("不能對自己使用順手牽羊");
        }

        HandCard card = player.getHand().getCard(cardId).orElseThrow(NoSuchElementException::new);

        // 謙遜等：目標不能成為順手牽羊的目標（mirror ContentmentBehaviorHandler）
        if (com.gaas.threeKingdoms.skill.registry.SkillEngine.isImmuneToCard(currentReactionPlayer, card)) {
            throw new IllegalStateException(String.format(
                    "%s cannot be targeted by Snatch (target immunity skill)", currentReactionPlayer.getId()));
        }

        String errorMessage = "對象沒手牌、裝備或者判定區的牌";
        if (currentReactionPlayer.getHandSize() == 0 && !currentReactionPlayer.getEquipment().hasAnyEquipment()
                && !currentReactionPlayer.hasAnyDelayScrollCard()) {
            throw new IllegalArgumentException(errorMessage);
        }

        // 奇才：使用錦囊無距離限制
        if (!com.gaas.threeKingdoms.skill.registry.SkillEngine.isScrollRangeUnlimited(player)
                && !game.isInSnatchEffectRange(player, currentReactionPlayer)) {
            throw new DistanceErrorException("Players are not within range.");
        }

        targetPlayerIdList.add(0, playerId);

        return new SnatchBehavior(game, player, targetPlayerIdList, currentReactionPlayer, cardId, playType, card);
    }
}
