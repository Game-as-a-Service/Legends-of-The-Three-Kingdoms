package com.gaas.threeKingdoms.controller.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 棄牌 request。支援兩種 body：
 * <ul>
 *   <li>新格式：{@code {"playerId": "player-a", "cardIds": ["BS8008"]}}</li>
 *   <li>舊格式（目前前端）：{@code ["BS8008"]}，此時 playerId 為 null，後端略過回合玩家身分檢查</li>
 * </ul>
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DiscardCardRequest {
    private String playerId;
    private List<String> cardIds;

    public static DiscardCardRequest from(JsonNode body) {
        if (body == null || body.isNull()) {
            throw new IllegalArgumentException("棄牌 request body 不可為空");
        }
        if (body.isArray()) {
            return new DiscardCardRequest(null, toCardIds(body));
        }
        if (body.isObject()) {
            JsonNode playerIdNode = body.get("playerId");
            String playerId = playerIdNode == null || playerIdNode.isNull() ? null : playerIdNode.asText();
            JsonNode cardIdsNode = body.get("cardIds");
            if (cardIdsNode == null || !cardIdsNode.isArray()) {
                throw new IllegalArgumentException("cardIds 必須是字串陣列");
            }
            return new DiscardCardRequest(playerId, toCardIds(cardIdsNode));
        }
        throw new IllegalArgumentException("棄牌 request body 必須是 cardId 陣列或 {playerId, cardIds}");
    }

    private static List<String> toCardIds(JsonNode array) {
        List<String> cardIds = new ArrayList<>();
        for (JsonNode node : array) {
            if (!node.isTextual()) {
                throw new IllegalArgumentException("cardIds 必須是字串陣列");
            }
            cardIds.add(node.asText());
        }
        return cardIds;
    }
}
