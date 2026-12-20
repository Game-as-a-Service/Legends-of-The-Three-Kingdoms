package com.gaas.threeKingdoms.skill.wu;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.events.AskSkillEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.Suit;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.trigger.ActivePhaseSkill;
import com.gaas.threeKingdoms.skill.trigger.ChoiceResolvableSkill;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 周瑜 (WU005) 反間 — 出牌階段（每回合 1 次）：令一名其他角色選擇一種花色，
 * 然後該角色獲得你的一張手牌並展示之；若花色與所選不同，你對其造成 1 點傷害（issue #189）。
 *
 * 標準版：給哪張牌不是周瑜決定，是目標「盲抽」周瑜的一張手牌。
 *
 * 兩段式：
 *   1. 周瑜 activate：targetPlayerId = 目標（cardIds 忽略，舊前端帶的牌 id 不採用）→
 *      push WaitingSkillEffect(反間) 問目標選花色並抽牌
 *   2. 目標 choice = SPADE / HEART / DIAMOND / CLUB，cardIds[0] = 周瑜手牌的 0-based index
 *      （手牌為隱藏資訊，等同盲選；同反饋）。未帶 index → 伺服器隨機抽一張。
 *      抽完才揭示並轉移牌；花色不符 → 目標受 1 傷。
 *      選花色與抽牌之間沒有任何資訊揭露，合併成同一個請求與「先選花色再抽」等價，也不需要額外的等待狀態。
 *
 * 猜錯的傷害走 Game#dealSkillDamage：來源為周瑜，觸發受傷後技能、HP 歸零進瀕死求桃。
 */
public class FanJianSkill implements ActivePhaseSkill, ChoiceResolvableSkill {

    public static final String GENERAL_ID = General.周瑜.getGeneralId();
    public static final String SKILL_NAME = "反間";
    public static final String PARAM_ZHOUYU_ID = "FANJIAN_ZHOUYU_ID";
    /** 目標可回的 choice：四種花色 */
    public static final List<String> SUIT_OPTIONS = List.of("SPADE", "HEART", "DIAMOND", "CLUB");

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
            throw new IllegalStateException("反間 每回合限發動一次");
        }
        if (self.getHandSize() == 0) {
            throw new IllegalArgumentException("反間 requires at least 1 hand card");
        }
        if (targetPlayerId == null || targetPlayerId.equals(self.getId())) {
            throw new IllegalArgumentException("反間 requires another player as target");
        }
        Player target = game.requireAliveTarget(targetPlayerId);
        game.getCurrentRound().getUsedOncePerTurnSkills().add(SKILL_NAME);

        WaitingSkillEffectBehavior waiting = new WaitingSkillEffectBehavior(game, target, SKILL_NAME);
        waiting.putParam(PARAM_ZHOUYU_ID, self.getId());
        game.updateTopBehavior(waiting);
        game.getCurrentRound().setActivePlayer(target);

        // 目標要回的是花色，不是「是否發動」：options 必須帶四種花色（同剛烈的教訓，否則照 options 畫按鈕的前端回不了合法答案）
        String askMessage = String.format("反間：%s 對 %s 發動反間，請 %s 選擇一種花色並抽取 %s 的一張手牌（花色不符受到 1 點傷害）",
                self.getGeneralName(), target.getGeneralName(), target.getGeneralName(), self.getGeneralName());
        return List.of(new AskSkillEffectEvent(SKILL_NAME, targetPlayerId, List.of(), self.getId(),
                        SUIT_OPTIONS, askMessage),
                game.getGameStatusEvent(askMessage));
    }

    @Override
    public List<DomainEvent> resolveChoice(Game game, WaitingSkillEffectBehavior waiting,
                                           String choice, List<String> cardIds, String targetPlayerId) {
        Suit guessedSuit;
        try {
            guessedSuit = Suit.valueOf(choice);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("反間 choice must be SPADE/HEART/DIAMOND/CLUB, got: " + choice);
        }
        Player target = waiting.getBehaviorPlayer();
        String zhouYuId = (String) waiting.getParam(PARAM_ZHOUYU_ID);
        Player zhouYu = game.getPlayer(zhouYuId);
        int index = pickIndex(zhouYu, cardIds);

        // 目標盲抽 → 揭示並轉移牌
        HandCard given = zhouYu.getHand().getCards().get(index);
        String cardId = given.getId();
        zhouYu.playCard(cardId);
        target.getHand().addCardToHand(given);

        game.getCurrentRound().setActivePlayer(game.getCurrentRound().getCurrentRoundPlayer());

        List<DomainEvent> events = new ArrayList<>();
        boolean suitMatches = given.getSuit() == guessedSuit;
        // 前端 log 只顯示事件的 message：結果要寫在 SkillEffectEvent 上（原本只有預設的「反間：X 發動」）
        // 戰報不寫出抽到哪張牌，只寫「獲得 周瑜 的一張手牌」；牌 id 仍在 dataCardIds 給前端
        String resultMessage = String.format("反間：%s 選擇%s，獲得 %s 的一張手牌 → %s",
                target.getGeneralName(), guessedSuit.getDisplayName(), zhouYu.getGeneralName(),
                suitMatches ? "猜中花色，不受傷" : "花色不符，受到 1 點傷害");
        events.add(new SkillEffectEvent(SKILL_NAME, target, !suitMatches,
                List.of(cardId), zhouYuId, resultMessage));
        if (!suitMatches) {
            // 先移除已完成的反間等待：受傷後技能（反饋 / 剛烈 / 遺計）只在 top 為空或相容 behavior 時觸發
            waiting.setIsOneRound(true);
            game.removeCompletedBehaviors();
            events.add(game.getGameStatusEvent(resultMessage));
            events.addAll(game.dealSkillDamage(zhouYu, target, 1));
            return events;
        }
        events.add(game.getGameStatusEvent(resultMessage));
        return events;
    }

    /** 目標抽的周瑜手牌 index：cardIds[0] 為 0-based index；未帶 → 隨機。 */
    private static int pickIndex(Player zhouYu, List<String> cardIds) {
        int handSize = zhouYu.getHandSize();
        if (handSize == 0) {
            throw new IllegalStateException("周瑜 has no hand card for 反間");
        }
        String pick = (cardIds != null && !cardIds.isEmpty()) ? cardIds.get(0) : null;
        if (pick == null || pick.isBlank()) {
            return ThreadLocalRandom.current().nextInt(handSize);
        }
        if (!pick.matches("\\d+")) {
            throw new IllegalArgumentException("反間 pick must be 周瑜's hand card index (0-based), got: " + pick);
        }
        int index = Integer.parseInt(pick);
        if (index >= handSize) {
            throw new IllegalArgumentException("Hand card index over size");
        }
        return index;
    }
}
