package com.gaas.threeKingdoms.skill.wei;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.events.AskSkillEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.context.DamageContext;
import com.gaas.threeKingdoms.skill.trigger.ChoiceResolvableSkill;
import com.gaas.threeKingdoms.skill.trigger.OnDamagedSkill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Stack;

/**
 * 郭嘉 (WEI006) 遺計（標準版）— 每受到 1 點傷害後，可觀看牌堆頂的兩張牌，然後將這些牌交給任意角色
 * （兩張給同一人、分給兩人、或交給自己皆可）。
 *
 * 兩段式（每一點傷害各一輪，彼此獨立）：
 *   1. ASK：AskSkillEffectEvent(options = ACCEPT / SKIP)。
 *      ACCEPT → 觀看牌堆頂兩張（牌仍留在堆頂，id 記在 params；牌堆不足先洗回棄牌堆），進入第 2 段。
 *      SKIP → 只放棄這一點傷害的遺計；尚有剩餘次數則再問下一次。
 *   2. DISTRIBUTE：AskSkillEffectEvent(dataCardIds = 觀看的牌, options = DISTRIBUTE)，牌 id 只推給郭嘉
 *      （spring PrivateSkillCardMasker）。回應 choice = DISTRIBUTE、cardIds = 這兩張、
 *      targetPlayerIds 與 cardIds 逐張對應（或只帶 targetPlayerId = 全部給同一人）。
 *      接收者必須存活（可為郭嘉自己）；全部驗證通過才從堆頂取牌。
 *
 * 受到 N 點傷害 → 最多問 N 次：本輪之後的剩餘次數記在 {@link #PARAM_REMAINING}，每一段結束後
 * 以新的 WaitingSkillEffect 取代自己（BehaviorData 泛用 params 還原，跨請求 reload-safe）。
 *
 * 舊前端相容（部署空窗）：第 1 段的 GIVE 視同 ACCEPT；第 2 段收到舊 choice 不卡局 ——
 * GIVE + targetPlayerId → 兩張都給該角色，ACCEPT / SKIP → 兩張都給郭嘉。
 *
 * AOE polling（南蠻/萬箭/方天畫戟）中亦觸發（mirror 反饋 #221 / 剛烈 #233，issue #250）：
 * 詢問插在 polling caller 之上，整條詢問鏈（含多次與第 2 段）收斂後由 {@link WaitingSkillEffectBehavior}
 * 的收鏈掃描讀取 caller 的 deferred 標記 resume 輪詢。瀕死不觸發；被救回後補問
 * （DyingAskPeachBehavior replay 以 1 點傷害計）。
 */
public class YiJiSkill implements OnDamagedSkill, ChoiceResolvableSkill {

    public static final String GENERAL_ID = General.郭嘉.getGeneralId();
    public static final String SKILL_NAME = "遺計";
    public static final String PARAM_STAGE = "YIJI_STAGE"; // ASK | DISTRIBUTE
    /** 本輪之後還能再問幾次（String；受 N 點傷害 → 第一輪為 N-1）。 */
    public static final String PARAM_REMAINING = "YIJI_REMAINING";
    public static final String PARAM_PEEKED_CARD_IDS = "YIJI_PEEKED_CARD_IDS";
    public static final String STAGE_ASK = "ASK";
    public static final String STAGE_DISTRIBUTE = "DISTRIBUTE";
    public static final String CHOICE_DISTRIBUTE = "DISTRIBUTE";
    public static final List<String> DISTRIBUTE_OPTIONS = List.of(CHOICE_DISTRIBUTE);
    private static final int PEEK_COUNT = 2;

    @Override
    public String getGeneralId() {
        return GENERAL_ID;
    }

    @Override
    public String getSkillName() {
        return SKILL_NAME;
    }

    @Override
    public List<DomainEvent> onDamaged(Game game, DamageContext ctx) {
        Player damaged = ctx.damagedPlayer();
        if (!damaged.isHPGreaterThanZero()) {
            return List.of();
        }
        Behavior top = game.isTopBehaviorEmpty() ? null : game.peekTopBehavior();
        if (top != null && !(top instanceof JianXiongCompatibleTopBehavior)) {
            return List.of(); // 非相容 host 不觸發
        }
        // polling caller（南蠻/萬箭）需保留底層 behavior，詢問鏈收斂後 resume 輪詢
        // （mirror 反饋 #221 / 剛烈 #233 樣板；收鏈由 WaitingSkillEffectBehavior 掃描處理）
        boolean isPollingCaller = top instanceof JianXiongCompatibleTopBehavior compatible
                && compatible.isPollingCaller();
        if (!isPollingCaller) {
            game.removeCompletedBehaviors();
        }
        int points = Math.max(1, ctx.points());
        return pushAsk(game, damaged, points - 1, isPollingCaller);
    }

    @Override
    public List<DomainEvent> resolveChoice(Game game, WaitingSkillEffectBehavior waiting,
                                           String choice, List<String> cardIds, String targetPlayerId) {
        return resolveChoice(game, waiting, choice, cardIds, targetPlayerId, null);
    }

    @Override
    public List<DomainEvent> resolveChoice(Game game, WaitingSkillEffectBehavior waiting,
                                           String choice, List<String> cardIds, String targetPlayerId,
                                           List<String> targetPlayerIds) {
        if (STAGE_DISTRIBUTE.equals(waiting.getParam(PARAM_STAGE))) {
            return resolveDistribute(game, waiting, choice, cardIds, targetPlayerId, targetPlayerIds);
        }
        if (targetPlayerIds != null && !targetPlayerIds.isEmpty()) {
            throw new IllegalArgumentException("遺計 targetPlayerIds 只用於 DISTRIBUTE");
        }
        return resolveAsk(game, waiting, choice);
    }

    // ===== 第 1 段：是否發動 =====

    private List<DomainEvent> resolveAsk(Game game, WaitingSkillEffectBehavior waiting, String choice) {
        Player guoJia = waiting.getBehaviorPlayer();
        int remaining = remainingOf(waiting);
        boolean resumePolling = isResumePolling(waiting);
        List<DomainEvent> events = new ArrayList<>();

        if ("SKIP".equals(choice)) {
            String message = guoJia.getGeneralName() + " 放棄遺計";
            events.add(new SkillEffectEvent(SKILL_NAME, guoJia.getId(), false, List.of(), null, message));
            events.add(game.getGameStatusEvent(message));
            events.addAll(continueOrFinish(game, waiting, guoJia, remaining, resumePolling));
            return events;
        }
        // GIVE：舊前端的「令他人獲得 1 張」，視同發動（第 2 段再決定給誰）
        if (!"ACCEPT".equals(choice) && !"GIVE".equals(choice)) {
            throw new IllegalArgumentException("Invalid YiJi choice: " + choice);
        }

        List<String> peekedIds = game.peekDeckTop(PEEK_COUNT).stream().map(HandCard::getId).toList();
        if (peekedIds.isEmpty()) {
            String message = guoJia.getGeneralName() + " 發動遺計，但牌堆已無牌";
            events.add(new SkillEffectEvent(SKILL_NAME, guoJia.getId(), true, List.of(), null, message));
            events.add(game.getGameStatusEvent(message));
            events.addAll(continueOrFinish(game, waiting, guoJia, remaining, resumePolling));
            return events;
        }

        WaitingSkillEffectBehavior distribute = new WaitingSkillEffectBehavior(game, guoJia, SKILL_NAME);
        distribute.putParam(PARAM_STAGE, STAGE_DISTRIBUTE);
        distribute.putParam(PARAM_REMAINING, String.valueOf(remaining));
        distribute.putParam(PARAM_PEEKED_CARD_IDS, new ArrayList<>(peekedIds));
        if (resumePolling) {
            distribute.putParam(WaitingSkillEffectBehavior.PARAM_RESUME_POLLING, "true");
        }
        popIfTop(game, waiting);
        game.updateTopBehavior(distribute);
        game.getCurrentRound().setActivePlayer(guoJia);

        // 公開訊息只講張數，不透露牌面
        String publicMessage = String.format("%s 發動遺計，觀看牌堆頂 %d 張牌", guoJia.getGeneralName(), peekedIds.size());
        String question = String.format("遺計：將這 %d 張牌交給任意角色（可交給自己）", peekedIds.size());
        events.add(new SkillEffectEvent(SKILL_NAME, guoJia.getId(), true, List.of(), null, publicMessage));
        events.add(new AskSkillEffectEvent(SKILL_NAME, guoJia.getId(), peekedIds, null, DISTRIBUTE_OPTIONS, question));
        events.add(game.getGameStatusEvent(publicMessage));
        return events;
    }

    // ===== 第 2 段：分牌 =====

    @SuppressWarnings("unchecked")
    private List<DomainEvent> resolveDistribute(Game game, WaitingSkillEffectBehavior waiting, String choice,
                                                List<String> cardIds, String targetPlayerId,
                                                List<String> targetPlayerIds) {
        Player guoJia = waiting.getBehaviorPlayer();
        List<String> peekedIds = new ArrayList<>((List<String>) waiting.getParam(PARAM_PEEKED_CARD_IDS));
        int remaining = remainingOf(waiting);
        boolean resumePolling = isResumePolling(waiting);

        // ---- 全部驗證通過才動牌 ----
        List<String> orderedCardIds;
        List<String> recipients;
        if (CHOICE_DISTRIBUTE.equals(choice)) {
            if (cardIds == null || cardIds.size() != peekedIds.size()
                    || new HashSet<>(cardIds).size() != cardIds.size()
                    || !new HashSet<>(cardIds).equals(new HashSet<>(peekedIds))) {
                throw new IllegalArgumentException("遺計 DISTRIBUTE cardIds must be exactly the peeked cards: " + peekedIds);
            }
            orderedCardIds = cardIds;
            if (targetPlayerIds != null && !targetPlayerIds.isEmpty()) {
                if (targetPlayerIds.size() != cardIds.size()) {
                    throw new IllegalArgumentException("遺計 targetPlayerIds must match cardIds one-to-one");
                }
                recipients = targetPlayerIds;
            } else if (targetPlayerId != null && !targetPlayerId.isEmpty()) {
                recipients = Collections.nCopies(cardIds.size(), targetPlayerId);
            } else {
                throw new IllegalArgumentException("遺計 DISTRIBUTE requires targetPlayerIds (or targetPlayerId)");
            }
        } else if ("GIVE".equals(choice) && targetPlayerId != null && !targetPlayerId.isEmpty()) {
            // 舊前端相容：「令他人獲得」→ 兩張都給該角色
            orderedCardIds = peekedIds;
            recipients = Collections.nCopies(peekedIds.size(), targetPlayerId);
        } else if ("ACCEPT".equals(choice) || "SKIP".equals(choice) || "GIVE".equals(choice)) {
            // 舊前端相容：看過的牌一定要交出去（不能放棄）→ 兩張都給郭嘉（等同舊版「自己摸 2」）
            orderedCardIds = peekedIds;
            recipients = Collections.nCopies(peekedIds.size(), guoJia.getId());
        } else {
            throw new IllegalArgumentException("Invalid YiJi choice at DISTRIBUTE stage: " + choice);
        }

        Map<String, List<String>> byRecipient = new LinkedHashMap<>();
        for (int i = 0; i < orderedCardIds.size(); i++) {
            Player recipient = findAlivePlayer(game, recipients.get(i));
            byRecipient.computeIfAbsent(recipient.getId(), k -> new ArrayList<>()).add(orderedCardIds.get(i));
        }
        List<String> topIds = game.getDeck().peekTop(peekedIds.size()).stream().map(HandCard::getId).toList();
        if (!topIds.equals(peekedIds)) {
            throw new IllegalStateException("遺計：牌堆頂已不是觀看時的牌 " + peekedIds + " / " + topIds);
        }

        // ---- 取牌、交出 ----
        Map<String, HandCard> dealt = new LinkedHashMap<>();
        for (HandCard card : game.getDeck().deal(peekedIds.size())) {
            dealt.put(card.getId(), card);
        }
        List<DomainEvent> events = new ArrayList<>();
        List<String> parts = new ArrayList<>();
        byRecipient.forEach((recipientId, ids) -> {
            Player recipient = game.getPlayer(recipientId);
            for (String id : ids) {
                recipient.getHand().addCardToHand(dealt.get(id));
            }
            // dataCardIds 只有郭嘉與該接收者看得到（spring PrivateSkillCardMasker）
            events.add(new SkillEffectEvent(SKILL_NAME, guoJia.getId(), true, ids, recipientId,
                    String.format("%s 發動遺計：將 %d 張牌交給 %s", guoJia.getGeneralName(), ids.size(),
                            recipient.getGeneralName())));
            parts.add(recipient.getGeneralName());
        });
        String message = String.format("%s 發動遺計：將 %d 張牌交給 %s", guoJia.getGeneralName(),
                orderedCardIds.size(), String.join("、", parts));
        events.add(game.getGameStatusEvent(message));
        events.addAll(continueOrFinish(game, waiting, guoJia, remaining, resumePolling));
        return events;
    }

    // ===== 多點傷害：下一輪 / 收尾 =====

    /**
     * 還有剩餘次數 → 以下一輪 ASK 取代本 waiting；否則 activePlayer 交回當前回合玩家
     * （本 waiting 留給 WaitingSkillEffectBehavior 標記完成、收鏈 / resume 輪詢）。
     */
    private static List<DomainEvent> continueOrFinish(Game game, WaitingSkillEffectBehavior current, Player guoJia,
                                                      int remaining, boolean resumePolling) {
        if (remaining > 0) {
            popIfTop(game, current);
            return pushAsk(game, guoJia, remaining - 1, resumePolling);
        }
        game.getCurrentRound().setActivePlayer(game.getCurrentRound().getCurrentRoundPlayer());
        return List.of();
    }

    private static List<DomainEvent> pushAsk(Game game, Player guoJia, int remainingAfter, boolean resumePolling) {
        WaitingSkillEffectBehavior waiting = new WaitingSkillEffectBehavior(game, guoJia, SKILL_NAME);
        waiting.putParam(PARAM_STAGE, STAGE_ASK);
        waiting.putParam(PARAM_REMAINING, String.valueOf(remainingAfter));
        if (resumePolling) {
            waiting.putParam(WaitingSkillEffectBehavior.PARAM_RESUME_POLLING, "true");
        }
        game.updateTopBehavior(waiting);
        game.getCurrentRound().setActivePlayer(guoJia);
        String message = remainingAfter > 0
                ? String.format("遺計：%s 受到傷害，是否發動遺計？（本次之後還可發動 %d 次）", guoJia.getGeneralName(), remainingAfter)
                : String.format("遺計：%s 受到傷害，是否發動遺計？", guoJia.getGeneralName());
        return List.of(new AskSkillEffectEvent(SKILL_NAME, guoJia.getId(), List.of(), null,
                AskSkillEffectEvent.ACCEPT_OR_SKIP, message));
    }

    /** 只移除已結算的本 waiting（必為 stack 頂），不動底下的 polling caller。 */
    private static void popIfTop(Game game, WaitingSkillEffectBehavior current) {
        Stack<Behavior> stack = game.getTopBehavior();
        if (!stack.isEmpty() && stack.peek() == current) {
            stack.pop();
        }
    }

    private static Player findAlivePlayer(Game game, String playerId) {
        if (playerId == null || playerId.isEmpty()) {
            throw new IllegalArgumentException("遺計 recipient is required");
        }
        Player player;
        try {
            player = game.getPlayer(playerId);
        } catch (NoSuchElementException e) {
            throw new IllegalArgumentException("遺計 recipient not found: " + playerId);
        }
        if (player.isAlreadyDeath() || !player.isHPGreaterThanZero()) {
            throw new IllegalArgumentException("遺計 recipient must be alive: " + playerId);
        }
        return player;
    }

    private static int remainingOf(WaitingSkillEffectBehavior waiting) {
        Object value = waiting.getParam(PARAM_REMAINING);
        if (value == null) {
            return 0;
        }
        return value instanceof Number n ? n.intValue() : Integer.parseInt(value.toString());
    }

    private static boolean isResumePolling(WaitingSkillEffectBehavior waiting) {
        return "true".equals(waiting.getParam(WaitingSkillEffectBehavior.PARAM_RESUME_POLLING));
    }
}
