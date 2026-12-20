package com.gaas.threeKingdoms.behavior.handler;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.PlayCardBehaviorHandler;
import com.gaas.threeKingdoms.behavior.behavior.NormalActiveKillBehavior;
import com.gaas.threeKingdoms.exception.DistanceErrorException;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.player.Player;

import java.util.List;
import java.util.Optional;

public class NormalActiveKillBehaviorHandler extends PlayCardBehaviorHandler {


    public NormalActiveKillBehaviorHandler(PlayCardBehaviorHandler next, Game game) {
        super(next, game);
    }

    //這個牌型是不是殺、目標是不是其他角色、targetPlayerIds 是不是他可以殺的距離、有沒出過殺、是不是當前人員
    // 驗證全部做完才呼叫 isPlayedValidCard（它會標記本回合已出殺），避免被拒絕的請求吃掉出殺次數
    @Override
    protected boolean match(String playerId, String cardId, List<String> reactionPlayers, String playType) {
        Optional<HandCard> cardOpt = getCard(cardId, getPlayer(playerId));
        HandCard card = cardOpt.orElseThrow(() -> new IllegalStateException("Player " + playerId + " have no this card: " + cardId));
        if (!(card instanceof Kill)) {
            return false;
        }
        Player player = game.getPlayer(playerId);
        Player target = game.getPlayer(reactionPlayers.get(0));
        // 目標必須存活（陣亡者已離開座位表，但 getPlayer 仍查得到）
        game.requireAliveTarget(target);
        // 殺的目標為「其他角色」
        if (player.getId().equals(target.getId())) {
            throw new IllegalArgumentException("不能對自己使用殺");
        }
        isDistanceTooLong(player, target);
        // 空城等：目標不能被殺指定
        if (com.gaas.threeKingdoms.skill.registry.SkillEngine.isImmuneToCard(target, card)) {
            throw new IllegalStateException(
                    String.format("%s cannot be targeted by Kill (target immunity skill)", target.getId()));
        }
        return isPlayedValidCard(cardId);
    }


    @Override
    protected Behavior doHandle(String playerId, String cardId, List<String> reactionPlayers, String playType) {
        Player player = game.getPlayer(playerId);
        HandCard killCard = player.getHand().getCard(cardId).get();
        return new NormalActiveKillBehavior(game, player, reactionPlayers, player, cardId, playType, killCard);
    }


    private boolean isPlayedValidCard(String cardId) {
        return game.getCurrentRound().isPlayedValidCard(cardId);
    }

    private boolean isDistanceTooLong(Player player, Player targetPlayer) {
        if (!game.isInAttackRange(player, targetPlayer)) {
            throw new DistanceErrorException("Players are not within range.");
        }
        return true;
    }
}
