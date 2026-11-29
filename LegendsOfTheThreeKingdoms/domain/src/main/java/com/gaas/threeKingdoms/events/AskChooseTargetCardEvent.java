package com.gaas.threeKingdoms.events;

import lombok.Getter;

import java.util.List;

/**
 * 順手牽羊／過河拆橋生效後（沒人出無懈，或無懈鏈為偶數），請使用者從目標「當下」的區域選一張牌。
 * name 為 AskChooseSnatchCardEvent 或 AskChooseDismantleCardEvent；
 * 使用者再呼叫 useSnatchEffect / useDismantleEffect（手牌給 index、裝備／判定區給 cardId）。
 */
@Getter
public class AskChooseTargetCardEvent extends DomainEvent {
    public static final String ASK_CHOOSE_SNATCH_CARD = "AskChooseSnatchCardEvent";
    public static final String ASK_CHOOSE_DISMANTLE_CARD = "AskChooseDismantleCardEvent";

    private final String playerId;
    private final String targetPlayerId;
    private final String cardId;
    private final int handCardCount;
    private final List<String> equipmentCardIds;
    private final List<String> delayScrollCardIds;

    public AskChooseTargetCardEvent(String name, String message, String playerId, String targetPlayerId, String cardId,
                                    int handCardCount, List<String> equipmentCardIds, List<String> delayScrollCardIds) {
        super(name, message);
        this.playerId = playerId;
        this.targetPlayerId = targetPlayerId;
        this.cardId = cardId;
        this.handCardCount = handCardCount;
        this.equipmentCardIds = equipmentCardIds;
        this.delayScrollCardIds = delayScrollCardIds;
    }
}
