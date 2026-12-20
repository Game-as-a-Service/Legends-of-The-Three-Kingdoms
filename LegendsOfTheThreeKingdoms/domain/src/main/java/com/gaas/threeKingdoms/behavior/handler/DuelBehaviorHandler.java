package com.gaas.threeKingdoms.behavior.handler;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.PlayCardBehaviorHandler;
import com.gaas.threeKingdoms.behavior.behavior.DuelBehavior;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.player.Player;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

public class DuelBehaviorHandler extends PlayCardBehaviorHandler {

    public DuelBehaviorHandler(PlayCardBehaviorHandler next, Game game) {
        super(next, game);
    }

    @Override
    protected boolean match(String playerId, String cardId, List<String> targetPlayerId, String playType) {
        Player player = getPlayer(playerId);
        Optional<HandCard> card = getCard(cardId, player);
        return card.filter(handCard -> handCard instanceof Duel).isPresent();
    }

    @Override
    protected Behavior doHandle(String playerId, String cardId, List<String> targetPlayerId, String playType) {
        Player player = game.getPlayer(playerId);
        Player currentReactionPlayer = game.getPlayer(targetPlayerId.get(0));
        // 目標必須存活（陣亡者已離開座位表，但 getPlayer 仍查得到）
        game.requireAliveTarget(currentReactionPlayer);

        HandCard card = player.getHand().getCard(cardId).orElseThrow(NoSuchElementException::new);

        // 決鬥不可以對自己使用
        if (playerId.equals(targetPlayerId.get(0))) {
            throw new IllegalArgumentException("不能對自己使用決鬥");
        }

        // 空城等：目標不能被決鬥指定
        if (com.gaas.threeKingdoms.skill.registry.SkillEngine.isImmuneToCard(currentReactionPlayer, card)) {
            throw new IllegalStateException(
                    String.format("%s cannot be targeted by Duel (target immunity skill)", currentReactionPlayer.getId()));
        }

        targetPlayerId.add(playerId); // 自己也是需要反應者

        return new DuelBehavior(game, player, targetPlayerId, currentReactionPlayer, cardId, playType, card);
    }
}
