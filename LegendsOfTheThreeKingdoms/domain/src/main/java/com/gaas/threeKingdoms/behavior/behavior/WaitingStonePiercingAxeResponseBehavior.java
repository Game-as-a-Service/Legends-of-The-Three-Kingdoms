package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.StonePiercingAxeCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 貫石斧效果等待回應
 * 攻擊者透過 playerUseStonePiercingAxeEffect API 選擇：
 *   - DISCARD_TWO：棄兩張牌（手牌或裝備區的牌，但不能是貫石斧本身）強制命中
 *   - SKIP：放棄效果，殺被閃抵銷
 * <p>
 * 實作 {@link JianXiongCompatibleTopBehavior}（非 polling caller）：強制命中造成傷害時本 behavior
 * 在 stack 頂，奸雄 / 反饋 / 剛烈 / 遺計等受傷後技能需能在此插入詢問。
 */
public class WaitingStonePiercingAxeResponseBehavior extends Behavior implements JianXiongCompatibleTopBehavior {

    /**
     * 貫石斧可棄的牌數：手牌 + 裝備區的牌，扣掉貫石斧本身（標準版 FAQ：不能棄貫石斧發動）。
     */
    public static int countDiscardableCards(Player player) {
        int count = player.getHand().getCards().size();
        for (EquipmentCard equipmentCard : player.getEquipment().getAllEquipmentCards()) {
            if (!(equipmentCard instanceof StonePiercingAxeCard)) {
                count++;
            }
        }
        return count;
    }

    public WaitingStonePiercingAxeResponseBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers,
                                                    Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, true, false, false);
    }

    public List<DomainEvent> resolveChoice(String respondingPlayerId, AskStonePiercingAxeEffectEvent.Choice choice, List<String> discardCardIds) {
        if (!behaviorPlayer.getId().equals(respondingPlayerId)) {
            throw new IllegalStateException(
                    String.format("player %s is not the attacker who should respond to StonePiercingAxe effect", respondingPlayerId));
        }

        List<DomainEvent> events = new ArrayList<>();
        Player attackerPlayer = behaviorPlayer;
        String targetPlayerId = reactionPlayers.get(0);
        Player targetPlayer = game.getPlayer(targetPlayerId);

        if (choice == AskStonePiercingAxeEffectEvent.Choice.SKIP) {
            // 不發動，殺被抵銷
            Round currentRound = game.getCurrentRound();
            currentRound.setActivePlayer(currentRound.getCurrentRoundPlayer());

            // 底下的 NormalActiveKillBehavior 也要 pop
            Behavior killBehavior = game.peekTopBehaviorSecondElement().orElse(null);
            if (killBehavior instanceof NormalActiveKillBehavior) {
                killBehavior.setIsOneRound(true);
            }

            isOneRound = true;
            events.add(game.getGameStatusEvent("貫石斧效果取消"));
            return events;
        }

        if (choice != AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO) {
            throw new IllegalArgumentException("Invalid StonePiercingAxe choice: " + choice);
        }

        // DISCARD_TWO：驗證兩張 cardIds
        if (discardCardIds == null || discardCardIds.size() != 2) {
            throw new IllegalArgumentException("DISCARD_TWO choice requires exactly 2 cardIds");
        }
        if (discardCardIds.get(0) != null && discardCardIds.get(0).equals(discardCardIds.get(1))) {
            throw new IllegalArgumentException("DISCARD_TWO cardIds must be two different cards");
        }

        // 驗證兩張牌都屬於 A（手牌或裝備區），且不能是貫石斧本身
        for (String discardCardId : discardCardIds) {
            if (discardCardId == null || discardCardId.isEmpty()) {
                throw new IllegalArgumentException("discardCardId cannot be empty");
            }
            boolean inHand = attackerPlayer.getHand().getCards().stream()
                    .anyMatch(c -> c.getId().equals(discardCardId));
            boolean inEquipment = attackerPlayer.getEquipment().hasThisEquipment(discardCardId);
            if (!inHand && !inEquipment) {
                throw new RuntimeException("Attacker does not have card: " + discardCardId);
            }
            if (inEquipment && attackerPlayer.getEquipment().getAllEquipmentCards().stream()
                    .anyMatch(e -> e.getId().equals(discardCardId) && e instanceof StonePiercingAxeCard)) {
                throw new IllegalArgumentException("貫石斧不能棄置自己發動效果: " + discardCardId);
            }
        }

        // 棄兩張牌
        int lostEquipmentCount = 0;
        int lostHandCount = 0;
        for (String discardCardId : discardCardIds) {
            boolean inHand = attackerPlayer.getHand().getCards().stream()
                    .anyMatch(c -> c.getId().equals(discardCardId));
            if (inHand) {
                HandCard discardedCard = attackerPlayer.playCard(discardCardId);
                game.getGraveyard().add(discardedCard);
                lostHandCount++;
            } else {
                // 裝備區
                EquipmentCard equipmentCard = attackerPlayer.getEquipment().getAllEquipmentCards().stream()
                        .filter(e -> e.getId().equals(discardCardId))
                        .findFirst()
                        .orElseThrow(() -> new RuntimeException("Equipment not found: " + discardCardId));
                attackerPlayer.getEquipment().removeEquipment(discardCardId);
                game.getGraveyard().add(equipmentCard);
                lostEquipmentCount++;
            }
        }

        events.add(new StonePiercingAxeTriggerEvent(attackerPlayer.getId(), targetPlayerId, discardCardIds));

        // 連營：棄掉的牌含最後一張手牌 → 摸牌。要在梟姬之前判斷（梟姬摸的牌會讓手牌不再是 0）；
        // 只棄裝備區的牌不算失去手牌。
        if (lostHandCount > 0) {
            events.addAll(SkillEngine.afterLoseHandCard(game, attackerPlayer));
        }

        // 梟姬：貫石斧的代價棄到裝備區的牌也算失去裝備（棄兩張裝備 → 摸四張）。
        // 必須在 getDamagedEvent / getGameStatusEvent 之前呼叫（兩者都會快照當下玩家狀態），
        // 摸牌事件也因此排在傷害事件之前。
        events.addAll(SkillEngine.afterLoseEquipment(game, attackerPlayer, lostEquipmentCount));

        // 強制命中：直接造成傷害。
        // 傷害前就把自己與底下的 NormalActiveKillBehavior 標為完成：受傷後技能（奸雄 / 反饋 等）
        // 會 removeCompletedBehaviors() 後把詢問 behavior 推到頂；若殺 behavior 未標完成會殘留在
        // 詢問之下。瀕死時 DyingAskPeachBehavior 推在頂，救援結束後一併 pop。
        isOneRound = true;
        Behavior killBehavior = game.peekTopBehaviorSecondElement().orElse(null);
        if (killBehavior instanceof NormalActiveKillBehavior) {
            killBehavior.setIsOneRound(true);
        }
        Round currentRound = game.getCurrentRound();
        int originalHp = targetPlayer.getHP();
        // SYSTEM_INTERNAL：這一步沒有人出牌，不產生 PlayCardEvent（否則前端會顯示成「被打的人 對 攻擊者 使用 殺」）
        List<DomainEvent> damagedEvents = game.getDamagedEvent(
                targetPlayerId, attackerPlayer.getId(), cardId, card, PlayType.SYSTEM_INTERNAL.getPlayType(),
                originalHp, targetPlayer, currentRound, Optional.empty());
        events.addAll(damagedEvents);

        events.add(game.getGameStatusEvent("貫石斧發動強制命中"));
        return events;
    }
}
