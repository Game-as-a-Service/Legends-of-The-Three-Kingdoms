package com.gaas.threeKingdoms.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.NormalActiveKillBehavior;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;
import lombok.Getter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
public class Behavior {
    protected Game game;
    protected Player behaviorPlayer; // 發動這個效果的人
    protected List<String> reactionPlayers; // 受到效果、需要反應者
    protected Player currentReactionPlayer; // 當前需要反應者
    protected String cardId;
    protected String playType;  //com.gaas.threeKingdoms.handcard.PlayType
    protected HandCard card;
    protected boolean isTargetPlayerNeedToResponse = true; // 別人要不要反應
    protected boolean isOneRound = true; // 是不是一回合就結束
    protected boolean isNeed2ndApiToUseEffect = false; // 是不是需要另外一隻 api 啟動卡牌效果
    protected final Map<String, Object> params; // 注意！ value Object 只能存基本類型

    public Behavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer,
                    String cardId, String playType, HandCard card, boolean isTargetPlayerNeedToResponse,
                    boolean isOneRound, boolean isNeed2ndApiToUseEffect) {
        this.game = game;
        this.behaviorPlayer = behaviorPlayer;
        this.reactionPlayers = reactionPlayers;
        this.currentReactionPlayer = currentReactionPlayer;
        this.cardId = cardId;
        this.playType = playType;
        this.card = card;
        this.isTargetPlayerNeedToResponse = isTargetPlayerNeedToResponse;
        this.isNeed2ndApiToUseEffect = isNeed2ndApiToUseEffect;
        this.isOneRound = isOneRound;
        this.params = new HashMap<>();
    }

    // hook
    public List<DomainEvent> playerAction() {
        return null;
    }

    // hook
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        return null;
    }

    // hook
    public List<DomainEvent> doBehaviorAction () {
        return null;
    }

    // hook: 被 Ward 取消時的自訂行為，回傳 null 表示走標準移除邏輯
    public List<DomainEvent> doWardCancelledAction() {
        return null;
    }

    /**
     * hook: 在執行 {@link #acceptVirtualKillResponse} 與棄牌之前的前置驗證。
     * 由 behavior 自行決定該場景需要什麼參數（例如 BorrowedSword 需要 targetPlayerId）。
     * <p>
     * 必須在棄牌之前呼叫；任何驗證失敗應直接 throw，避免 state 在 invalid input 下被部分 mutate。
     * default: no-op。
     */
    public void validateBeforeVirtualKillResponse(String playerId, String targetPlayerId) {
        // default: no-op
    }

    /**
     * hook: 被動出殺回應的實際目標。BorrowedSword 固定為攻擊目標 C（請求值不符直接 throw）；
     * 其他場景原樣回傳（BarbarianInvasion / Duel 可為 null）。必須在棄牌前呼叫。
     */
    public String resolveVirtualKillTarget(String playerId, String targetPlayerId) {
        return targetPlayerId;
    }

    /**
     * hook: 被動虛擬殺回應（丈八蛇矛 / 轉化技武聖、龍膽 / 激將共用）。
     * 由 BarbarianInvasion / Duel / BorrowedSword 等 ask-Kill behavior override。
     * 棄牌已在 Game 層處理；implementation 只需推進 reaction 狀態。
     * source 決定要發的出殺事件與訊息（{@link VirtualKillResponseSource}），不影響結算。
     * <p>
     * targetPlayerId 在 BorrowedSword 場景下為玩家指定的攻擊目標；
     * BarbarianInvasion / Duel 場景下可為 null（target 由 behavior state 決定）。
     * 呼叫前 Game 層應已執行 {@link #validateBeforeVirtualKillResponse}。
     */
    public List<DomainEvent> acceptVirtualKillResponse(String playerId, String targetPlayerId, HandCard virtualKill,
                                                       List<String> discardedCardIds, VirtualKillResponseSource source) {
        throw new UnsupportedOperationException(
                getClass().getSimpleName() + " does not accept virtual kill response");
    }

    public List<DomainEvent> responseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        throwExceptionWhenPlayerIsNotInReactionPlayers(playerId);
        return doResponseToPlayerAction(playerId, targetPlayerId, cardId, playType);
    }

    private void throwExceptionWhenPlayerIsNotInReactionPlayers(String playerId) {
        if (!reactionPlayers.contains(playerId)) {
            throw new IllegalStateException(
                    String.format("%s 不是當前需要回應的玩家", playerId));
        }
    }

    protected void playerPlayCard(Player player, Player targetPlayer, String cardId) {
        HandCard handCard = player.playCard(cardId);
        game.updateRoundInformation(targetPlayer, handCard);
        game.getGraveyard().add(handCard);
    }

    protected void playerPlayEquipmentCard(Player player, Player targetPlayer, String cardId) {
        HandCard handCard = player.playCard(cardId);
        game.updateRoundInformation(targetPlayer, handCard);
    }

    /**
     * 主動換裝：新裝備蓋掉同欄位的舊裝備 → 舊裝備離開裝備區。
     * <p>
     * 裝備卡的 effect() 是直接覆寫 Equipment 欄位參考，舊裝備不會經過任何「移除」流程，
     * 所以進棄牌堆與觸發「失去裝備」技能都得在這裡補。
     * 官方梟姬只界定「失去裝備區裡的牌」、未限定來源，自己換裝也算失去 → 觸發。
     *
     * @param originEquipment 被蓋掉的舊裝備，null（原本該欄位是空的）表示沒有失去任何裝備
     */
    protected List<DomainEvent> discardReplacedEquipment(EquipmentCard originEquipment) {
        if (originEquipment == null) return List.of();
        game.getGraveyard().add(originEquipment);
        return SkillEngine.afterLoseEquipment(game, behaviorPlayer, 1);
    }

    /**
     * 延時錦囊（樂不思蜀 / 閃電）放進判定區：從手牌移出，但**不進棄牌堆**。
     * 牌在判定區時若同時在棄牌堆，洗牌時會被洗回牌堆、被人摸走（同一張牌出現兩次）。
     * 真正離開判定區時才進棄牌堆：判定完（Game#judgePlayerShouldDelay）、閃電劈中、被過河拆橋拆掉。
     */
    protected void playerPlayDelayScrollCardNotUpdateActivePlayer(Player player, String cardId) {
        player.playCard(cardId);
        game.getCurrentRound().setCurrentCard(card);
    }

    protected void playerPlayCardNotUpdateActivePlayer(Player player, String cardId) {
        HandCard handCard = player.playCard(cardId);
        game.getCurrentRound().setCurrentCard(card);
        game.getGraveyard().add(handCard);
    }

    public void putParam(String key, Object value) {
        params.put(key, value);
    }

    public Object getParam(String key) {
        return params.get(key);
    }

    public boolean isOneRound() {
        return isOneRound;
    }

    public void setIsOneRound(boolean isOneRound) {
        this.isOneRound = isOneRound;
    }

    public boolean isTargetPlayerNeedToResponse() {
        return isTargetPlayerNeedToResponse;
    }

    public boolean isNeed2ndApiToUseEffect() {
        return isNeed2ndApiToUseEffect;
    }

    public void setIsTargetPlayerNeedToResponse(boolean isTargetPlayerNeedToResponse) {
        this.isTargetPlayerNeedToResponse = isTargetPlayerNeedToResponse;
    }

    public void setCardId(String cardId) {
        this.cardId = cardId;
    }

    public void setCard(HandCard card) {
        this.card = card;
    }

    public boolean judgeWhetherRemoveTopBehavior() {
        return this instanceof NormalActiveKillBehavior;
    }

}
