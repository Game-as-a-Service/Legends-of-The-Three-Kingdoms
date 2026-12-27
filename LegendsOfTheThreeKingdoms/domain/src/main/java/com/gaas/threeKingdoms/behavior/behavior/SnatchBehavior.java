package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskChooseTargetCardEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SnatchEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;

import java.util.ArrayList;
import java.util.List;

/** 順手牽羊：先問無懈，生效後使用者選目標一張牌（手牌／裝備區／判定區）收入手牌。流程見 {@link TargetAreaCardScrollBehavior}。 */
public class SnatchBehavior extends TargetAreaCardScrollBehavior {
    public SnatchBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card);
    }

    @Override
    protected String scrollName() {
        return "順手牽羊";
    }

    @Override
    protected String askEventName() {
        return AskChooseTargetCardEvent.ASK_CHOOSE_SNATCH_CARD;
    }

    @Override
    protected String actionVerb() {
        return "拿走";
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
                behaviorPlayer.getHand().addCardToHand(chosenCard);
                events.add(new SnatchEvent(behaviorPlayer.getId(), targetPlayer.getId(), chosenCard.getId(),
                        String.format("%s 偷走了 %s 的手牌 %s", playerGeneralName, targetPlayerGeneralName, chosenCard.getName())));
            }
            case EQUIPMENT -> {
                targetPlayer.getEquipment().removeEquipment(chosenCard.getId());
                behaviorPlayer.getHand().addCardToHand(chosenCard);
                events.add(new SnatchEvent(behaviorPlayer.getId(), targetPlayer.getId(), chosenCard.getId(),
                        String.format("%s 偷走了 %s 的裝備 %s", playerGeneralName, targetPlayerGeneralName, chosenCard.getName())));
                // 梟姬：失去裝備 → 摸牌
                events.addAll(SkillEngine.afterLoseEquipment(game, targetPlayer, 1));
            }
            case JUDGEMENT -> {
                targetPlayer.removeDelayScrollCard(chosenCard.getId());
                // 國色等轉化的延時錦囊離開判定區後就是原本那張牌
                behaviorPlayer.getHand().addCardToHand(chosenCard);
                events.add(new SnatchEvent(behaviorPlayer.getId(), targetPlayer.getId(), chosenCard.getId(),
                        String.format("%s 拿走了 %s 判定區的 %s", playerGeneralName, targetPlayerGeneralName, chosenCard.getName())));
            }
        }
        return events;
    }
}
