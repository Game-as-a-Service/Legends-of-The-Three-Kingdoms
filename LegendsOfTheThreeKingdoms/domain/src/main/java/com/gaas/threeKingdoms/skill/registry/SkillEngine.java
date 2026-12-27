package com.gaas.threeKingdoms.skill.registry;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.Skill;
import com.gaas.threeKingdoms.skill.context.DamageContext;
import com.gaas.threeKingdoms.skill.trigger.BeforeAskDodgeSkill;
import com.gaas.threeKingdoms.skill.trigger.OnDamagedSkill;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SkillEngine {

    private SkillEngine() {
    }

    public static List<DomainEvent> onDamaged(Game game, DamageContext ctx) {
        Player damaged = ctx.damagedPlayer();
        if (damaged == null) {
            return List.of();
        }
        GeneralCard general = damaged.getGeneralCard();
        if (general == null) {
            return List.of();
        }
        List<DomainEvent> events = new ArrayList<>();
        for (Skill skill : SkillRegistry.of(general.getGeneralId())) {
            if (skill instanceof OnDamagedSkill onDamaged) {
                events.addAll(onDamaged.onDamaged(game, ctx));
            }
        }
        return events;
    }

    /**
     * AskDodge 前介入鉤點：iterate damaged 武將綁定的技能，第一個回傳非 empty 的 win。
     * caller 用 {@code intercepted.ifPresentOrElse(events::addAll, () -> events.add(new AskDodgeEvent(...)))}。
     */
    public static Optional<List<DomainEvent>> beforeAskDodge(Game game, Player damaged, Behavior parentBehavior) {
        if (damaged == null) {
            return Optional.empty();
        }
        GeneralCard general = damaged.getGeneralCard();
        if (general == null) {
            return Optional.empty();
        }
        for (Skill skill : SkillRegistry.of(general.getGeneralId())) {
            if (skill instanceof BeforeAskDodgeSkill beforeAsk) {
                Optional<List<DomainEvent>> result = beforeAsk.beforeAskDodge(game, damaged, parentBehavior);
                if (result.isPresent()) {
                    return result;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * 問閃（含護駕等 AskDodge 前介入）：有技能攔截 → 回傳攔截事件；否則回傳 {@code AskDodgeEvent(target)}。
     * host 必須是之後能以 {@link com.gaas.threeKingdoms.behavior.HuJiaCompatibleAskDodgeBehavior#acceptDodgeFromHuJia}
     * 接手「視為打出閃」的 behavior（殺 / 萬箭 / 方天畫戟）。
     */
    public static List<DomainEvent> askDodge(Game game, Player target, Behavior host) {
        Optional<List<DomainEvent>> intercepted = beforeAskDodge(game, target, host);
        if (intercepted.isPresent()) {
            return new java.util.ArrayList<>(intercepted.get());
        }
        return new java.util.ArrayList<>(List.of(new com.gaas.threeKingdoms.events.AskDodgeEvent(target)));
    }

    // ===== Batch 1 被動/鎖定技 helper =====

    private static List<Skill> skillsOf(Player player) {
        if (player == null || player.getGeneralCard() == null) {
            return List.of();
        }
        return SkillRegistry.of(player.getGeneralCard().getGeneralId());
    }

    /** 馬術等：自己與其他角色的距離修正（負值 = 縮短），下限保護由 caller 處理。 */
    public static int distanceDeltaToOthers(Player player) {
        int delta = 0;
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.DistanceDeltaSkill d) {
                delta += d.distanceDeltaToOthers();
            }
        }
        return delta;
    }

    /** 咆哮等：出牌階段使用殺是否無次數限制。 */
    public static boolean isKillCountUnlimited(Player player) {
        return skillsOf(player).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.trigger.KillCountUnlimitedSkill);
    }

    /** 英姿(+1) / 裸衣(-1，需當回合已發動)：摸牌階段抽牌數修正。 */
    /**
     * 摸牌階段：需宣告的鎖定技（英姿）各廣播一則 SkillEffectEvent，
     * 例「英姿：周瑜 摸牌階段多摸 1 張牌（共 3 張）」。
     */
    public static List<DomainEvent> drawPhaseAnnouncements(Game game, Player player, int totalDraw) {
        List<DomainEvent> events = new java.util.ArrayList<>();
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.DrawPhaseDeltaSkill d && d.announcesOnDraw()) {
                int delta = d.drawCardDelta(game, player);
                if (delta == 0) continue;
                String message = String.format("%s：%s 摸牌階段%s %d 張牌（共 %d 張）",
                        skill.getSkillName(), player.getGeneralName(), delta > 0 ? "多摸" : "少摸",
                        Math.abs(delta), totalDraw);
                events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                        skill.getSkillName(), player.getId(), true, List.of(), null, message));
            }
        }
        return events;
    }

    public static int drawPhaseDelta(Game game, Player player) {
        int delta = 0;
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.DrawPhaseDeltaSkill d) {
                delta += d.drawCardDelta(game, player);
            }
        }
        return delta;
    }

    /**
     * 裸衣：判定階段之後、摸牌之前詢問許褚是否發動（改主動觸發；mirror 洛神 #227 樣板）。
     * 非許褚回 empty list（caller 直接摸牌）；許褚 → push WaitingSkillEffect(裸衣) 暫停，
     * ACCEPT/SKIP 由 LuoYiSkill.resolveChoice 接續摸牌流程。
     */
    public static List<DomainEvent> luoYiAskActivation(Game game, Player roundPlayer,
                                                       boolean contentmentSuccess) {
        boolean hasLuoYi = skillsOf(roundPlayer).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.wei.LuoYiSkill);
        if (!hasLuoYi) {
            return List.of();
        }
        var waiting = new com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior(
                game, roundPlayer, com.gaas.threeKingdoms.skill.wei.LuoYiSkill.SKILL_NAME);
        waiting.putParam(com.gaas.threeKingdoms.skill.wei.LuoYiSkill.PARAM_CONTENTMENT_SUCCESS,
                String.valueOf(contentmentSuccess));
        game.updateTopBehavior(waiting);
        game.getCurrentRound().setActivePlayer(roundPlayer);
        return List.of(
                new com.gaas.threeKingdoms.events.AskSkillEffectEvent(
                        com.gaas.threeKingdoms.skill.wei.LuoYiSkill.SKILL_NAME,
                        roundPlayer, List.of(), null),
                game.getGameStatusEvent("裸衣：詢問 " + roundPlayer.getGeneralName() + " 是否發動"));
    }

    /**
     * 突襲：判定階段之後、摸牌之前詢問張遼是否發動（標準版：摸牌階段，可放棄摸牌，改為獲得至多兩名
     * 其他角色的各一張手牌）。非張遼、或沒有任何其他存活角色有手牌（FAQ：至少要有一名有手牌的角色）→ 回 empty。
     */
    public static List<DomainEvent> tuXiAskActivation(Game game, Player roundPlayer, boolean contentmentSuccess) {
        boolean hasTuXi = skillsOf(roundPlayer).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.wei.TuXiSkill);
        if (!hasTuXi) {
            return List.of();
        }
        List<String> candidates = game.getSeatingChart().getPlayers().stream()
                .filter(p -> !p.equals(roundPlayer) && p.getHandSize() > 0)
                .map(Player::getId).toList();
        if (candidates.isEmpty()) {
            return List.of();
        }
        var waiting = new com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior(
                game, roundPlayer, com.gaas.threeKingdoms.skill.wei.TuXiSkill.SKILL_NAME);
        waiting.putParam(com.gaas.threeKingdoms.skill.wei.TuXiSkill.PARAM_CONTENTMENT_SUCCESS,
                String.valueOf(contentmentSuccess));
        game.updateTopBehavior(waiting);
        game.getCurrentRound().setActivePlayer(roundPlayer);
        String message = String.format("突襲：%s 要發動突襲嗎？（放棄摸牌，改為獲得至多兩名其他角色的各一張手牌）",
                roundPlayer.getGeneralName());
        return List.of(
                new com.gaas.threeKingdoms.events.AskSkillEffectEvent(
                        com.gaas.threeKingdoms.skill.wei.TuXiSkill.SKILL_NAME, roundPlayer,
                        List.of(), null, com.gaas.threeKingdoms.events.AskSkillEffectEvent.ACCEPT_OR_SKIP, message),
                game.getGameStatusEvent(message));
    }

    /** 手牌上限（預設 = 當前 HP；HandLimitSkill 可覆寫）。 */
    public static int handCardLimit(Player player) {
        int limit = player.getHP();
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.HandLimitSkill h) {
                limit = Math.max(limit, h.handLimit(player));
            }
        }
        return limit;
    }

    /** 謙遜 / 空城等：target 是否不能成為 card 的目標。 */
    public static boolean isImmuneToCard(Player target, com.gaas.threeKingdoms.handcard.HandCard card) {
        return skillsOf(target).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.trigger.TargetImmunitySkill t
                        && t.isImmune(target, card));
    }

    /** 集智等：使用錦囊後額外摸牌數（0 = 不觸發）。 */
    public static int drawCountAfterScrollUsed(Player player) {
        int count = 0;
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterScrollUsedSkill a) {
                count += a.drawCountAfterScrollUsed();
            }
        }
        return count;
    }

    /**
     * 集智等：使用（非延時）錦囊後的摸牌事件。每個觸發的技能先發一則 SkillEffectEvent
     * （「黃月英 發動集智，摸 1 張牌」，前端戰報看得到是哪個技能），再接摸牌事件。
     * 原本只發 DrawCardEvent（訊息只有「玩家摸牌」），看不出是集智。
     */
    public static List<DomainEvent> afterScrollUsedDrawEvents(Game game, Player player) {
        List<DomainEvent> events = new ArrayList<>();
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterScrollUsedSkill a) {
                int n = a.drawCountAfterScrollUsed();
                if (n <= 0) continue;
                events.add(skillDrawAnnouncement(skill, player, n));
                events.add(game.drawCardToPlayer(player, false, n));
            }
        }
        return events;
    }

    private static com.gaas.threeKingdoms.events.SkillEffectEvent skillDrawAnnouncement(Skill skill, Player player, int n) {
        return new com.gaas.threeKingdoms.events.SkillEffectEvent(skill.getSkillName(), player, true, List.of(), null,
                String.format("%s 發動%s，摸 %d 張牌", player.getGeneralName(), skill.getSkillName(), n));
    }

    /** 奇才等：使用錦囊是否無距離限制。 */
    public static boolean isScrollRangeUnlimited(Player player) {
        return skillsOf(player).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.trigger.ScrollRangeUnlimitedSkill);
    }

    /** 連營等：失去最後一張手牌後摸牌數（0 = 不觸發）。 */
    public static int drawCountAfterLoseLastHandCard(Player player) {
        int count = 0;
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterLoseLastHandCardSkill a) {
                count += a.drawCountAfterLoseLastHandCard();
            }
        }
        return count;
    }

    /**
     * 連營等：player 手牌被移走後若已歸零 → 補摸（無技能或仍有手牌回 empty list）。
     * 用於他人移走手牌的路徑（過河拆橋、反饋、突襲；順手牽羊因謙遜無法指定陸遜），自己出牌／棄牌的路徑在 Game 內處理。
     */
    public static List<DomainEvent> afterLoseHandCard(Game game, Player player) {
        if (player.getHandSize() != 0) return List.of();
        // 死亡時棄光手牌不算：死人不再發動連營，否則摸到的牌會留在死人手上、從牌堆消失
        if (player.isAlreadyDeath()) return List.of();
        // 連營等：每個觸發的技能先發 SkillEffectEvent（「陸遜 發動連營，摸 1 張牌」）再摸牌
        List<DomainEvent> events = new ArrayList<>();
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterLoseLastHandCardSkill a) {
                int n = a.drawCountAfterLoseLastHandCard();
                if (n <= 0) continue;
                events.add(skillDrawAnnouncement(skill, player, n));
                events.add(game.drawCardToPlayer(player, false, n));
            }
        }
        return events;
    }

    /** 裸衣等：attacker 對 sourceCard 造成傷害的加成點數。 */
    public static int extraDamage(Game game, Player attacker, com.gaas.threeKingdoms.handcard.HandCard sourceCard) {
        int extra = 0;
        for (Skill skill : skillsOf(attacker)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.DamageBoostSkill d) {
                extra += d.extraDamage(game, attacker, sourceCard);
            }
        }
        return extra;
    }

    /** 激將等：AskKill 前介入鉤點（mirror beforeAskDodge）。 */
    public static Optional<List<DomainEvent>> beforeAskKill(Game game, Player asked, Behavior parentBehavior) {
        for (Skill skill : skillsOf(asked)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.BeforeAskKillSkill beforeAsk) {
                Optional<List<DomainEvent>> result = beforeAsk.beforeAskKill(game, asked, parentBehavior);
                if (result.isPresent()) {
                    return result;
                }
            }
        }
        return Optional.empty();
    }

    /** 救援：主公孫權瀕死、其他吳勢力出桃 → 額外回復量（0 = 不加成）。 */
    public static int jiuYuanExtraHeal(Player dyingPlayer, Player peachGiver) {
        if (peachGiver == null || peachGiver.equals(dyingPlayer)) {
            return 0;
        }
        boolean hasJiuYuan = skillsOf(dyingPlayer).stream()
                .anyMatch(sk -> sk instanceof com.gaas.threeKingdoms.skill.wu.JiuYuanSkill);
        if (!hasJiuYuan) {
            return 0;
        }
        if (dyingPlayer.getRoleCard() == null
                || dyingPlayer.getRoleCard().getRole() != com.gaas.threeKingdoms.rolecard.Role.MONARCH) {
            return 0;
        }
        if (peachGiver.getFaction() != com.gaas.threeKingdoms.generalcard.Faction.WU) {
            return 0;
        }
        return 1;
    }

    /** 克己：呂蒙本回合未使用過殺 → 略過棄牌階段。 */
    public static boolean canSkipDiscardPhase(Game game, Player player) {
        boolean hasKeJi = skillsOf(player).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.wu.KeJiSkill);
        return hasKeJi && !game.getCurrentRound().isKillPlayedThisTurn();
    }

    // ===== Batch 2 受傷/判定觸發技 helper =====

    /** 天妒等：判定牌生效後的處理（取牌等）。 */
    public static List<DomainEvent> afterJudgement(Game game, Player judgementOwner,
                                                   com.gaas.threeKingdoms.handcard.HandCard judgementCard) {
        List<DomainEvent> events = new ArrayList<>();
        for (Skill skill : skillsOf(judgementOwner)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterJudgementSkill a) {
                events.addAll(a.afterJudgement(game, judgementOwner, judgementCard));
            }
        }
        return events;
    }

    /** 梟姬等：失去裝備後補摸的張數（0 = 不觸發）。 */
    public static int drawCountAfterLoseEquipment(Player player) {
        int count = 0;
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterLoseEquipmentSkill a) {
                count += a.drawCountAfterLoseEquipment();
            }
        }
        return count;
    }

    /**
     * 梟姬等：失去 lostCount 張裝備牌後的補摸事件。
     * <p>
     * 官方梟姬是 per-card（「每當你失去一張裝備區裡的牌」）→ 一次失去 N 張摸 2N，
     * 故張數以 lostCount 相乘。無此類技能（或 lostCount <= 0）回 empty list，
     * caller 可無條件 addAll。
     * <p>
     * 先廣播 SkillEffectEvent 再廣播摸牌事件：前端遊戲 log 只讀 message，少了技能事件
     * 就只看到「玩家摸牌」，看不出是梟姬發動（使用者回報）。
     * <p>
     * caller 注意：本方法會當場把牌加進手牌，所以必須在 {@code getGameStatusEvent}／
     * {@code getDamagedEvent} 之前呼叫，否則那份快照的 hand 不含這幾張牌。
     */
    public static List<DomainEvent> afterLoseEquipment(Game game, Player player, int lostCount) {
        if (lostCount <= 0) return List.of();
        int drawCount = drawCountAfterLoseEquipment(player) * lostCount;
        if (drawCount <= 0) return List.of();
        List<DomainEvent> events = new ArrayList<>();
        for (Skill skill : skillsOf(player)) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.AfterLoseEquipmentSkill a
                    && a.drawCountAfterLoseEquipment() > 0) {
                events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                        a.getSkillName(), player.getId(), true, List.of(), null,
                        String.format("%s：%s 失去 %d 張裝備，摸 %d 張牌",
                                a.getSkillName(), player.getGeneralName(), lostCount,
                                a.drawCountAfterLoseEquipment() * lostCount)));
            }
        }
        events.add(game.drawCardToPlayer(player, false, drawCount));
        return events;
    }

    /**
     * 洛神：回合開始判定階段先詢問甄姬是否發動（issue #227 改主動觸發）。
     * 非甄姬回 empty list；有洛神 → push WaitingSkillEffect(洛神) 並回詢問事件
     * （caller 檢查 topBehavior 為 WaitingSkillEffectBehavior 時中止回合開始流程）。
     * ACCEPT 後判定 loop（黑收續判、紅停，不再逐輪詢問）由
     * {@link com.gaas.threeKingdoms.skill.wei.LuoShenSkill#resolveChoice} 進入 {@link #luoShenContinueLoop}。
     */
    public static List<DomainEvent> luoShenAskActivation(Game game, Player roundPlayer) {
        boolean hasLuoShen = skillsOf(roundPlayer).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.wei.LuoShenSkill);
        if (!hasLuoShen) {
            return List.of();
        }
        var waiting = new com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior(
                game, roundPlayer, com.gaas.threeKingdoms.skill.wei.LuoShenSkill.SKILL_NAME);
        game.updateTopBehavior(waiting);
        game.getCurrentRound().setActivePlayer(roundPlayer);
        return List.of(
                new com.gaas.threeKingdoms.events.AskSkillEffectEvent(
                        com.gaas.threeKingdoms.skill.wei.LuoShenSkill.SKILL_NAME,
                        roundPlayer, List.of(), null),
                game.getGameStatusEvent("洛神：詢問 " + roundPlayer.getGeneralName() + " 是否發動"));
    }

    /** 洛神判定 loop 本體（鬼才 resume 後續判亦由此進入）；每張判定牌抽出後先過鬼才暫停點。 */
    public static List<DomainEvent> luoShenContinueLoop(Game game, Player roundPlayer) {
        List<DomainEvent> events = new ArrayList<>();
        while (true) {
            com.gaas.threeKingdoms.handcard.HandCard judgement = game.drawCardForCardEffect(1).get(0);
            java.util.Optional<List<DomainEvent>> paused = com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.tryPause(
                    game, roundPlayer, judgement,
                    com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.TYPE_LUO_SHEN, "洛神", java.util.Map.of());
            if (paused.isPresent()) {
                events.addAll(paused.get());
                return events;
            }
            if (!luoShenResolveOne(game, roundPlayer, judgement, events)) {
                return events;
            }
        }
    }

    /** 以指定判定牌結算一次洛神判定；黑色 → 收入手牌並回 true（續判），紅色 → 回 false（停）。 */
    public static boolean luoShenResolveOne(Game game, Player roundPlayer,
                                            com.gaas.threeKingdoms.handcard.HandCard judgement,
                                            List<DomainEvent> events) {
        boolean black = judgement.getSuit() == com.gaas.threeKingdoms.handcard.Suit.SPADE
                || judgement.getSuit() == com.gaas.threeKingdoms.handcard.Suit.CLUB;
        String judgementDesc = judgement.judgementDescription();
        String message = black
                ? String.format("洛神判定：%s → 黑色，收入手牌續判", judgementDesc)
                : String.format("洛神判定：%s → 紅色，停止", judgementDesc);
        events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                com.gaas.threeKingdoms.skill.wei.LuoShenSkill.SKILL_NAME,
                roundPlayer, black, List.of(judgement.getId()), null, message));
        if (black) {
            game.getGraveyard().removeCard(judgement.getId())
                    .ifPresent(card -> roundPlayer.getHand().addCardToHand(card));
        }
        return black;
    }

    /** 鐵騎：攻擊者是否持有鐵騎（馬超）。 */
    public static boolean hasTieQi(Player attacker) {
        return skillsOf(attacker).stream()
                .anyMatch(s -> s instanceof com.gaas.threeKingdoms.skill.shu.TieQiSkill);
    }

    /**
     * 鐵騎：以指定判定牌結算（判定牌已抽出、已過鬼才暫停點）。
     * 判定事件一律回傳（成功或失敗都要廣播）；successOut[0] 告知 caller 是否生效
     * （生效 → 跳過 AskDodge 直接結算傷害）。
     */
    public static List<DomainEvent> tieQiResolvedEvents(Game game, Player attacker, Player target,
                                                        com.gaas.threeKingdoms.handcard.HandCard judgement,
                                                        boolean[] successOut) {
        // 標準版鐵騎：判定結果為紅色（紅心／方塊）→ 該角色不能使用閃響應此殺
        boolean success = judgement.getSuit() == com.gaas.threeKingdoms.handcard.Suit.HEART
                || judgement.getSuit() == com.gaas.threeKingdoms.handcard.Suit.DIAMOND;
        successOut[0] = success;
        List<DomainEvent> events = new ArrayList<>();
        // 帶判定結果訊息（使用者回報：只顯示「鐵騎：xxx 發動」看不到判定牌與結果）
        String judgementDesc = judgement.judgementDescription();
        String message = success
                ? String.format("鐵騎判定：%s → 紅色，生效，%s 不能出閃",
                        judgementDesc, target.getGeneralName())
                : String.format("鐵騎判定：%s → 黑色，未生效，照常問閃", judgementDesc);
        events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                com.gaas.threeKingdoms.skill.shu.TieQiSkill.SKILL_NAME,
                attacker, success, List.of(judgement.getId()), target.getId(), message));
        events.addAll(afterJudgement(game, attacker, judgement));
        return events;
    }

    /**
     * 此角色能否打出一張殺（借刀殺人／決鬥判斷「無殺可出」時用）：
     * 手牌有殺、丈八蛇矛（兩張手牌當殺）、激將（主公劉備請蜀將代出），
     * 或任一轉化技能把手牌（技能允許時含裝備區）轉成殺（龍膽：閃、武聖：紅色牌）。
     * 原本只看殺與丈八蛇矛，趙雲只有閃時借刀殺人直接被奪武器、決鬥直接扣血，沒有機會發動龍膽。
     */
    public static boolean canProduceKill(Game game, Player player) {
        if (player.getHand().getCards().stream().anyMatch(c -> c instanceof com.gaas.threeKingdoms.handcard.basiccard.Kill)) {
            return true;
        }
        if (com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard.canUseAsKill(player)) {
            return true;
        }
        if (com.gaas.threeKingdoms.skill.shu.JiJiangSkill.canActivate(game, player)) {
            return true;
        }
        String asKill = com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL;
        return SkillRegistry.of(player.getGeneralCard().getGeneralId()).stream()
                .filter(sk -> sk instanceof com.gaas.threeKingdoms.skill.trigger.CardConversionSkill)
                .map(sk -> (com.gaas.threeKingdoms.skill.trigger.CardConversionSkill) sk)
                .anyMatch(conv -> player.getHand().getCards().stream().anyMatch(c -> conv.canConvert(c, asKill))
                        || (conv.allowsEquipmentSource() && player.getEquipment().getAllEquipmentCards().stream()
                                .anyMatch(c -> conv.canConvert(c, asKill))));
    }
}
