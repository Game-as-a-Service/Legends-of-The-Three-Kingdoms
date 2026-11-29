package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskChooseTargetCardEvent;
import com.gaas.threeKingdoms.events.DismantleEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;

import java.util.ArrayList;
import java.util.List;

/** 過河拆橋（含奇襲）：先問無懈，生效後使用者選目標一張牌（手牌／裝備區／判定區）棄掉。流程見 {@link TargetAreaCardScrollBehavior}。 */
public class DismantleBehavior extends TargetAreaCardScrollBehavior {
    public DismantleBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card);
    }

    @Override
    protected String scrollName() {
        return "過河拆橋";
    }

    @Override
    protected String askEventName() {
        return AskChooseTargetCardEvent.ASK_CHOOSE_DISMANTLE_CARD;
    }

    @Override
    protected String actionVerb() {
        return "拆掉";
    }

    @Override
    protected boolean allowsJudgementArea() {
        return true;
    }

    @Override
    protected List<DomainEvent> takeCard(Player targetPlayer, HandCard chosenCard, Area area) {
        List<DomainEvent> events = new ArrayList<>();
        String playerGeneralName = behaviorPlayer.getGeneralName();
        String targetPlayerGeneralName = targetPlayer.getGeneralName();
        switch (area) {
            case HAND -> {
                targetPlayer.getHand().getCards().remove(chosenCard);
                game.getGraveyard().add(chosenCard);
                events.add(new DismantleEvent(behaviorPlayer.getId(), targetPlayer.getId(), chosenCard.getId(),
                        String.format("%s 拆掉了 %s 的手牌 %s", playerGeneralName, targetPlayerGeneralName, chosenCard.getName())));
                // 連營：被拆掉最後一張手牌 → 摸牌
                events.addAll(SkillEngine.afterLoseHandCard(game, targetPlayer));
            }
            case EQUIPMENT -> {
                targetPlayer.getEquipment().removeEquipment(chosenCard.getId());
                game.getGraveyard().add(chosenCard);
                events.add(new DismantleEvent(behaviorPlayer.getId(), targetPlayer.getId(), chosenCard.getId(),
                        String.format("%s 拆掉了 %s 的裝備 %s", playerGeneralName, targetPlayerGeneralName, chosenCard.getName())));
                // 梟姬：失去裝備 → 摸牌
                events.addAll(SkillEngine.afterLoseEquipment(game, targetPlayer, 1));
            }
            case JUDGEMENT -> {
                targetPlayer.removeDelayScrollCard(chosenCard.getId());
                game.getGraveyard().add(chosenCard);
                events.add(new DismantleEvent(behaviorPlayer.getId(), targetPlayer.getId(), chosenCard.getId(),
                        String.format("%s 拆掉了 %s 判定區的 %s", playerGeneralName, targetPlayerGeneralName, chosenCard.getName())));
            }
        }
        return events;
    }
}
