package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.AskChooseTargetCardEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.PlayCardEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Stage;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TARGET_PLAYER_IDS;
import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TRIGGER_PLAYER_ID;

/**
 * 順手牽羊／過河拆橋（含奇襲轉化的過河拆橋）共用流程，依標準版：
 * <ol>
 *   <li>出牌 → 有人持無懈可擊就先問無懈（不能無懈自己的牌）</li>
 *   <li>被無懈抵銷（奇數）→ 錦囊進棄牌堆、什麼都不拿（WardBehavior 移除本 behavior）</li>
 *   <li>生效（無人持無懈或偶數）→ {@link #doBehaviorAction()} 發 {@link AskChooseTargetCardEvent}，
 *       本 behavior 留在 stack 頂端等使用者選牌</li>
 *   <li>useSnatchEffect / useDismantleEffect → {@link #chooseTargetCard}：以目標「當下」的手牌（index）／
 *       裝備區／判定區（cardId）結算</li>
 * </ol>
 * 舊流程是出牌後立刻選牌、無懈鏈結束才結算：選到的手牌若在無懈鏈中被目標打出（例如那張就是無懈），
 * 結算時會把棄牌堆裡的牌再拿一次（複製牌），目標原本的牌卻還在。
 */
public abstract class TargetAreaCardScrollBehavior extends Behavior {

    /**
     * 舊版前端相容：舊前端在出牌後、無懈詢問期間就送 useXxxEffect。
     * 先暫存「選擇」（手牌 index / cardId，而不是具體的牌），生效時再對目標當下的狀態結算；
     * 暫存無效（index 沒牌、cardId 已不在）就改發 {@link AskChooseTargetCardEvent}。
     * 跨請求狀態 → BehaviorData 需還原。
     */
    public static final String PARAM_PRESELECTED_HAND_CARD_INDEX = "PRESELECTED_TARGET_HAND_CARD_INDEX";
    public static final String PARAM_PRESELECTED_CARD_ID = "PRESELECTED_TARGET_CARD_ID";

    protected TargetAreaCardScrollBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer,
                                           String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, true, false, true);
    }

    /** 錦囊名稱（訊息用）。 */
    protected abstract String scrollName();

    /** {@link AskChooseTargetCardEvent} 的 event name。 */
    protected abstract String askEventName();

    /** 詢問訊息裡的動作（「拿走」／「拆掉」）。 */
    protected abstract String actionVerb();

    /**
     * 判定區的牌能不能選。過河拆橋可以；順手牽羊維持既有規則（SnatchBehaviorHandler 只看手牌與裝備，
     * 判定區不列入可選）。
     */
    protected abstract boolean allowsJudgementArea();

    /** 對選定的牌結算（牌仍在目標的區域內，由實作移走）。 */
    protected abstract List<DomainEvent> takeCard(Player targetPlayer, HandCard chosenCard, Area area);

    protected enum Area {HAND, EQUIPMENT, JUDGEMENT}

    @Override
    public List<DomainEvent> playerAction() {
        List<DomainEvent> events = new ArrayList<>();
        playerPlayCardNotUpdateActivePlayer(behaviorPlayer, cardId);

        events.add(new PlayCardEvent(
                "出牌",
                behaviorPlayer.getId(),
                currentReactionPlayer.getId(),
                cardId,
                playType));

        if (game.doesAnyPlayerHaveWard(behaviorPlayer.getId())) {
            game.getCurrentRound().setStage(Stage.Wait_Accept_Ward_Effect);

            Behavior wardBehavior = new WardBehavior(
                    game,
                    null,
                    game.whichPlayersHaveWard(behaviorPlayer.getId()).stream().map(Player::getId).collect(Collectors.toList()),
                    null,
                    cardId,
                    PlayType.INACTIVE.getPlayType(),
                    card,
                    true
            );
            wardBehavior.putParam(WARD_TRIGGER_PLAYER_ID, behaviorPlayer.getId());
            wardBehavior.putParam(WARD_TARGET_PLAYER_IDS, List.of(currentReactionPlayer.getId()));

            game.updateTopBehavior(wardBehavior);
            events.addAll(wardBehavior.playerAction());
        } else {
            events.addAll(doBehaviorAction());
        }
        events.add(game.getGameStatusEvent("發動" + scrollName()));
        return events;
    }

    /**
     * 錦囊生效（沒人持無懈，或無懈鏈結束為偶數）：請使用者選牌。
     * 不在這裡發 GameStatusEvent — 由 caller（出牌 / 出無懈）在 stage、activePlayer 定案後發。
     */
    @Override
    public List<DomainEvent> doBehaviorAction() {
        Player targetPlayer = game.getPlayer(currentReactionPlayer.getId());
        game.getCurrentRound().setStage(Stage.Normal);
        game.getCurrentRound().setActivePlayer(behaviorPlayer);

        if (!hasAnyCard(targetPlayer)) {
            // 目標在無懈鏈中把牌打光了（例如最後一張就是無懈可擊）→ 沒有牌可拿，錦囊結束
            isOneRound = true;
            return new ArrayList<>();
        }

        List<DomainEvent> preselected = resolvePreselection(targetPlayer);
        if (preselected != null) {
            return preselected;
        }

        List<DomainEvent> events = new ArrayList<>();
        events.add(new AskChooseTargetCardEvent(
                askEventName(),
                String.format("請 %s 選擇要%s %s 的哪一張牌", behaviorPlayer.getGeneralName(), actionVerb(), targetPlayer.getGeneralName()),
                behaviorPlayer.getId(),
                targetPlayer.getId(),
                cardId,
                targetPlayer.getHandSize(),
                targetPlayer.getEquipment().getAllEquipmentCards().stream().map(HandCard::getId).collect(Collectors.toList()),
                allowsJudgementArea() ? targetPlayer.getDelayScrollCardIds() : new ArrayList<>()));
        return events;
    }

    /**
     * 錦囊生效後，使用者選定目標的一張牌（手牌給 targetCardIndex，裝備區／判定區給 cardId）。
     * 一律對目標「當下」的狀態結算；index 超出、cardId 不在目標區域 → IllegalArgumentException（400）。
     */
    public List<DomainEvent> chooseTargetCard(String playerId, String targetPlayerId, String chosenCardId, Integer targetCardIndex) {
        validatePlayers(playerId, targetPlayerId);
        Player targetPlayer = game.getPlayer(currentReactionPlayer.getId());
        Chosen chosen = resolveChoice(targetPlayer, chosenCardId, targetCardIndex);

        List<DomainEvent> events = new ArrayList<>(takeCard(targetPlayer, chosen.card(), chosen.area()));
        isOneRound = true;
        events.add(game.getGameStatusEvent(scrollName() + "效果"));
        return events;
    }

    /** 舊版前端相容：無懈詢問期間送來的選擇先暫存（見 {@link #PARAM_PRESELECTED_HAND_CARD_INDEX}）。 */
    public List<DomainEvent> preselectTargetCard(String playerId, String targetPlayerId, String chosenCardId, Integer targetCardIndex) {
        validatePlayers(playerId, targetPlayerId);
        if (targetCardIndex == null && StringUtils.isBlank(chosenCardId)) {
            throw new IllegalArgumentException("Either cardId or targetCardIndex must be provided.");
        }
        putParam(PARAM_PRESELECTED_HAND_CARD_INDEX, targetCardIndex);
        putParam(PARAM_PRESELECTED_CARD_ID, targetCardIndex != null ? null : chosenCardId);
        List<DomainEvent> events = new ArrayList<>();
        events.add(game.getGameStatusEvent(String.format("等待無懈可擊結算後再結算%s", scrollName())));
        return events;
    }

    private List<DomainEvent> resolvePreselection(Player targetPlayer) {
        Object index = getParam(PARAM_PRESELECTED_HAND_CARD_INDEX);
        String preselectedCardId = (String) getParam(PARAM_PRESELECTED_CARD_ID);
        Chosen chosen = null;
        if (index instanceof Number n && targetPlayer.getHandSize() > 0) {
            // 目標在無懈鏈中可能打出了手牌 → index 以當下手牌重新對應（超出就取最後一張）
            int i = Math.max(0, Math.min(n.intValue(), targetPlayer.getHandSize() - 1));
            chosen = new Chosen(targetPlayer.getHand().getCards().get(i), Area.HAND);
        } else if (StringUtils.isNotBlank(preselectedCardId)) {
            chosen = findInAreas(targetPlayer, preselectedCardId);
        }
        if (chosen == null) {
            return null;
        }
        List<DomainEvent> events = new ArrayList<>(takeCard(targetPlayer, chosen.card(), chosen.area()));
        isOneRound = true;
        return events;
    }

    private void validatePlayers(String playerId, String targetPlayerId) {
        if (!behaviorPlayer.getId().equals(playerId)) {
            throw new IllegalStateException(String.format("%s 不是 %s 的使用者", playerId, scrollName()));
        }
        if (!currentReactionPlayer.getId().equals(targetPlayerId)) {
            throw new IllegalArgumentException(String.format("%s 不是 %s 的目標", targetPlayerId, scrollName()));
        }
    }

    private Chosen resolveChoice(Player targetPlayer, String chosenCardId, Integer targetCardIndex) {
        if (targetCardIndex != null) {
            List<HandCard> cards = targetPlayer.getHand().getCards();
            if (targetCardIndex < 0 || targetCardIndex >= cards.size()) {
                throw new IllegalArgumentException("Hand card index over size");
            }
            return new Chosen(cards.get(targetCardIndex), Area.HAND);
        }
        if (StringUtils.isBlank(chosenCardId)) {
            throw new IllegalArgumentException("Either cardId or targetCardIndex must be provided.");
        }
        Chosen chosen = findInAreas(targetPlayer, chosenCardId);
        if (chosen == null) {
            throw new IllegalArgumentException("Player doesn't have this cardId in equipment or delayScrollCard");
        }
        return chosen;
    }

    private Chosen findInAreas(Player targetPlayer, String chosenCardId) {
        if (targetPlayer.getEquipment().hasThisEquipment(chosenCardId)) {
            return new Chosen(PlayCard.findById(chosenCardId), Area.EQUIPMENT);
        }
        if (allowsJudgementArea() && targetPlayer.hasThisDelayScrollCard(chosenCardId)) {
            return new Chosen(PlayCard.findById(chosenCardId), Area.JUDGEMENT);
        }
        return null;
    }

    private boolean hasAnyCard(Player targetPlayer) {
        return targetPlayer.getHandSize() > 0
                || targetPlayer.getEquipment().hasAnyEquipment()
                || (allowsJudgementArea() && targetPlayer.hasAnyDelayScrollCard());
    }

    /** 被打斷的回應（出牌時本 behavior 在頂端）一律拒絕 — 只能透過 useXxxEffect 選牌。 */
    @Override
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        throw new IllegalStateException(String.format("請先選擇%s的目標牌", scrollName()));
    }

    private record Chosen(HandCard card, Area area) {
    }
}
