package com.gaas.threeKingdoms.skill.wu;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;
import com.gaas.threeKingdoms.skill.trigger.ActivePhaseSkill;

import java.util.ArrayList;
import java.util.List;

/**
 * 孫權 (WU001) 制衡（標準版）— 出牌階段限一次，棄置任意張牌（手牌+裝備），然後摸等量的牌（issue #183）。
 * cardIds = 要棄的牌（手牌 id 或裝備 id）。次數記在 Round.usedOncePerTurnSkills（可持久化，換回合自動重置）。
 */
public class ZhiHengSkill implements ActivePhaseSkill {

    public static final String GENERAL_ID = General.孫權.getGeneralId();
    public static final String SKILL_NAME = "制衡";

    @Override
    public String getGeneralId() {
        return GENERAL_ID;
    }

    @Override
    public String getSkillName() {
        return SKILL_NAME;
    }

    @Override
    public List<DomainEvent> activate(Game game, Player self, String choice,
                                      List<String> cardIds, String targetPlayerId) {
        if (game.getCurrentRound().getUsedOncePerTurnSkills().contains(SKILL_NAME)) {
            throw new IllegalStateException("制衡 每回合限發動一次");
        }
        if (cardIds == null || cardIds.isEmpty()) {
            throw new IllegalArgumentException("制衡 requires at least 1 card to discard");
        }
        // 先驗證全部的牌都在手牌或裝備區，才動任何一張（避免棄一半才拋例外、又沒記到次數）
        for (String cardId : cardIds) {
            if (self.getHand().getCard(cardId).isEmpty() && !self.getEquipment().hasThisEquipment(cardId)) {
                throw new IllegalArgumentException("Card not in hand or equipment: " + cardId);
            }
        }
        if (cardIds.stream().distinct().count() != cardIds.size()) {
            throw new IllegalArgumentException("制衡 cardIds must not contain duplicates");
        }
        game.getCurrentRound().getUsedOncePerTurnSkills().add(SKILL_NAME);
        int lostEquipmentCount = 0;
        for (String cardId : cardIds) {
            if (self.getHand().getCard(cardId).isPresent()) {
                HandCard discarded = self.playCard(cardId);
                game.getGraveyard().add(discarded);
            } else if (self.getEquipment().hasThisEquipment(cardId)) {
                HandCard equipment = self.getEquipment().getAllEquipmentCards().stream()
                        .filter(c -> c.getId().equals(cardId)).findFirst().orElseThrow();
                self.getEquipment().removeEquipment(cardId);
                game.getGraveyard().add(equipment);
                lostEquipmentCount++;
            } else {
                throw new IllegalArgumentException("Card not in hand or equipment: " + cardId);
            }
        }
        List<DomainEvent> events = new ArrayList<>();
        events.add(new SkillEffectEvent(SKILL_NAME, self, true, cardIds, null,
                String.format("%s 發動制衡，棄 %d 張、摸 %d 張", self.getGeneralName(), cardIds.size(), cardIds.size())));
        events.add(game.drawCardToPlayer(self, false, cardIds.size()));
        // 梟姬：棄到裝備區的牌也算失去裝備 → 制衡摸完再額外摸 2N。
        // 目前沒有武將同時擁有制衡（孫權）與梟姬（孫尚香），此處屬 hook 一致性，
        // 避免日後有第三個武將／換將機制時漏掉；見 XiaoJiSkill javadoc。
        events.addAll(SkillEngine.afterLoseEquipment(game, self, lostEquipmentCount));
        events.add(game.getGameStatusEvent(String.format("%s 發動制衡，棄 %d 張、摸 %d 張", self.getGeneralName(), cardIds.size(), cardIds.size())));
        return events;
    }
}
