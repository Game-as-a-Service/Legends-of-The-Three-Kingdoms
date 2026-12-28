package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Round;

import java.util.ArrayList;
import java.util.List;

/**
 * 青龍偃月刀效果等待回應
 * 攻擊者透過 playerUseGreenDragonCrescentBladeEffect API 選擇：
 *   - KILL：再出一張殺對同一目標
 *   - SKIP：放棄效果，殺被閃抵銷
 */
public class WaitingGreenDragonCrescentBladeResponseBehavior extends Behavior {

    public WaitingGreenDragonCrescentBladeResponseBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers,
                                                            Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, true, false, false);
    }

    public List<DomainEvent> resolveChoice(String respondingPlayerId, AskGreenDragonCrescentBladeEffectEvent.Choice choice, String killCardId) {
        // behaviorPlayer 是攻擊者（出殺的人），reactionPlayers 包含攻擊者（因為他要做選擇）
        if (!behaviorPlayer.getId().equals(respondingPlayerId)) {
            throw new IllegalStateException(
                    String.format("player %s is not the attacker who should respond to GreenDragonCrescentBlade effect", respondingPlayerId));
        }

        List<DomainEvent> events = new ArrayList<>();
        Player attackerPlayer = behaviorPlayer;
        String targetPlayerId = reactionPlayers.get(0);

        if (choice == AskGreenDragonCrescentBladeEffectEvent.Choice.SKIP) {
            // 不發動，殺被抵銷
            Round currentRound = game.getCurrentRound();
            currentRound.setActivePlayer(currentRound.getCurrentRoundPlayer());

            // 底下的 NormalActiveKillBehavior 也要設 isOneRound = true 才會被 pop
            Behavior killBehavior = game.peekTopBehaviorSecondElement().orElse(null);
            if (killBehavior instanceof NormalActiveKillBehavior) {
                killBehavior.setIsOneRound(true);
            }

            isOneRound = true;
            events.add(game.getGameStatusEvent("青龍偃月刀效果取消"));
            return events;
        }

        if (choice != AskGreenDragonCrescentBladeEffectEvent.Choice.KILL) {
            throw new IllegalArgumentException("Invalid GreenDragonCrescentBlade choice: " + choice);
        }

        // KILL 選擇：需要 cardId
        if (killCardId == null || killCardId.isEmpty()) {
            throw new IllegalArgumentException("KILL choice requires a killCardId");
        }

        // 空城等目標免疫：目標此時不能成為殺的目標（如諸葛亮以最後一張手牌出閃）→ 不能追殺
        // （正常流程在問青龍前已排除；此處為防呆，須在移動任何牌之前）
        if (com.gaas.threeKingdoms.skill.registry.SkillEngine.isImmuneToCard(
                game.getPlayer(targetPlayerId), new com.gaas.threeKingdoms.handcard.basiccard.VirtualKill())) {
            throw new IllegalStateException(String.format(
                    "%s cannot be targeted by Kill (target immunity skill)", targetPlayerId));
        }

        if (!(game.peekTopBehaviorSecondElement().orElse(null) instanceof NormalActiveKillBehavior normalKill)) {
            throw new IllegalStateException("Expected NormalActiveKillBehavior below WaitingGreenDragonCrescentBladeResponseBehavior");
        }

        // 殺，或以武聖／龍膽當殺的牌 → 棄牌堆（不合法時丟例外，牌不會移動，仍可重選）
        HandCard killCard = game.discardAsKill(attackerPlayer, killCardId, game.getPlayer(targetPlayerId), events);

        // 發出 PlayCardEvent + GreenDragonCrescentBladeTriggerEvent
        events.add(new PlayCardEvent("出牌", attackerPlayer.getId(), targetPlayerId, killCardId, com.gaas.threeKingdoms.handcard.PlayType.ACTIVE.getPlayType()));
        events.add(new GreenDragonCrescentBladeTriggerEvent(attackerPlayer.getId(), targetPlayerId, killCardId));
        // 連營：青龍偃月刀追加的殺是最後一張手牌 → 摸牌
        events.addAll(com.gaas.threeKingdoms.skill.registry.SkillEngine.afterLoseHandCard(game, attackerPlayer));

        // 本 behavior 先離開 stack，追殺的詢問（流離、鬼才、護駕…）才會直接疊在殺上
        isOneRound = true;
        game.getTopBehavior().remove(this);
        events.addAll(normalKill.restartWithNewKill(killCardId, killCard));

        events.add(game.getGameStatusEvent("青龍偃月刀發動"));
        return events;
    }
}
