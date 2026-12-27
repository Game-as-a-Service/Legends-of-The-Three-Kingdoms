package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.GameOver;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.VirtualKill;
import com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.skill.context.DamageContext;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;
import com.gaas.threeKingdoms.skill.wu.JiuYuanSkill;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.gaas.threeKingdoms.handcard.PlayCard.isPeachCard;

@Getter
public class DyingAskPeachBehavior extends Behavior implements com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior {

    /**
     * 致命傷的 sourceCard.id 與 attackerPlayerId — 在 revival branch 用來 replay
     * SkillEngine.onDamaged（FAQ：曹操瀕死被救回後仍可發動奸雄）。null 表示
     * 不適合 replay（一般情況下 VirtualKill 不在 PlayCard.factory 或非殺類傷害）。
     * <p>
     * 若致命傷源自丈八蛇矛（VirtualKill），改用 pendingViperSpearDiscardCardIds
     * 持有兩張棄牌 id，replay 時 JianXiongSkill 透過 DyingAskPeachBehavior 取得。
     * 轉化殺（武聖 / 龍膽的 VirtualKill）同樣用此欄位帶被轉化的真實來源牌 id。
     */
    private final String pendingSourceCardId;
    private final String pendingAttackerPlayerId;
    private final List<String> pendingViperSpearDiscardCardIds;
    /**
     * 被救回後要補摸的牌數（0 = 不摸）。苦肉「失去 1 點體力，然後摸兩張牌」：
     * HP 1 發動會先進瀕死，救回後才摸牌、死了就不摸。
     * 要跨 HTTP 請求存活，必須經 BehaviorData 持久化（不可用記憶體 callback，見 #209）。
     */
    private int pendingDrawOnRevival = 0;
    /**
     * 致命傷的傷害點數（閃電 3、裸衣的殺 2…）。救回後補問受傷後技能時要帶：
     * 遺計是「每受到 1 點傷害」各問一次。同樣經 BehaviorData 持久化。
     */
    private int pendingDamagePoints = 1;

    public DyingAskPeachBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        this(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, null, null, null);
    }

    public DyingAskPeachBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card,
                                  String pendingSourceCardId, String pendingAttackerPlayerId,
                                  List<String> pendingViperSpearDiscardCardIds) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, true, false, false);
        this.pendingSourceCardId = pendingSourceCardId;
        this.pendingAttackerPlayerId = pendingAttackerPlayerId;
        this.pendingViperSpearDiscardCardIds = pendingViperSpearDiscardCardIds == null
                ? null
                : List.copyOf(pendingViperSpearDiscardCardIds);
        this.reactionPlayers = peachAskOrder(game, behaviorPlayer).stream().map(Player::getId).toList();
    }

    /**
     * 求桃順序（標準版）：從當前回合角色開始，依座位順序詢問所有存活角色（含瀕死者自己）。
     * 當前回合角色已死亡（不在座位表）或沒有回合時，從其座位之後第一位存活角色開始；
     * 完全推算不到時退回從瀕死者開始。
     */
    public static List<Player> peachAskOrder(Game game, Player dyingPlayer) {
        List<Player> seated = game.getSeatingChart().getPlayers();
        int start = startIndexOfPeachAsk(game, seated);
        if (start < 0) {
            start = Math.max(0, seated.indexOf(dyingPlayer));
        }
        List<Player> ordered = new ArrayList<>();
        ordered.addAll(seated.subList(start, seated.size()));
        ordered.addAll(seated.subList(0, start));
        return ordered;
    }

    /** 第一位被問桃的角色。 */
    public static Player firstPeachAskPlayer(Game game, Player dyingPlayer) {
        List<Player> ordered = peachAskOrder(game, dyingPlayer);
        return ordered.isEmpty() ? dyingPlayer : ordered.get(0);
    }

    private static int startIndexOfPeachAsk(Game game, List<Player> seated) {
        Round round = game.getCurrentRound();
        Player roundPlayer = round == null ? null : round.getCurrentRoundPlayer();
        if (roundPlayer == null) {
            return -1;
        }
        int idx = seated.indexOf(roundPlayer);
        if (idx >= 0) {
            return idx;
        }
        // 當前回合角色已死亡（已移出座位表）→ 依原始座位順序找其後第一位存活角色
        List<Player> allPlayers = game.getPlayers();
        int seat = allPlayers.indexOf(roundPlayer);
        if (seat < 0) {
            return -1;
        }
        for (int i = 1; i <= allPlayers.size(); i++) {
            int candidate = seated.indexOf(allPlayers.get((seat + i) % allPlayers.size()));
            if (candidate >= 0) {
                return candidate;
            }
        }
        return -1;
    }

    /**
     * 從 MongoDB 還原時使用：沿用持久化的求桃順序，不依還原當下的狀態重算。
     */
    public void restoreReactionPlayers(List<String> persistedReactionPlayers) {
        if (persistedReactionPlayers != null && !persistedReactionPlayers.isEmpty()) {
            this.reactionPlayers = List.copyOf(persistedReactionPlayers);
        }
    }

    @Override
    public List<DomainEvent> playerAction() {
        return null;
    }

    @Override
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        // 救的一定是這次瀕死的人；不採用請求帶的 targetPlayerId，帶錯會讓別人直接死亡
        targetPlayerId = behaviorPlayer.getId();
        Player dyingPlayer = game.getPlayer(targetPlayerId);
        Player currentPlayer = game.getPlayer(playerId);
        int originalHp = dyingPlayer.getHP();
        List<DomainEvent> events = new ArrayList<>();
        if (isSkip(playType)) {
            Round currentRound = game.getCurrentRound();
            PlayCardEvent playCardEvent = new PlayCardEvent("不出牌", playerId, targetPlayerId, cardId, playType);
            events.add(playCardEvent);
            if (isLastReactionPlayer(playerId)) {
                isOneRound = true;
                game.removeDyingPlayer(dyingPlayer);

                if (onlyTraitorsRemain()) {
                    SettlementEvent settlementEvent = new SettlementEvent(dyingPlayer);
                    GameOverEvent gameOverEvent = new GameOverEvent("內奸獲勝", getWinners(game.getPlayers(), List.of(Role.TRAITOR)));
                    game.enterPhase(new GameOver(game));
                    events.addAll(List.of(settlementEvent, gameOverEvent));
                    events.add(game.getGameStatusEvent(String.format("%s 死亡", dyingPlayer.getGeneralName())));
                    return events;
                } else if (isMonarch(dyingPlayer)) {
                    SettlementEvent settlementEvent = new SettlementEvent(dyingPlayer);
                    GameOverEvent gameOverEvent = new GameOverEvent(game.createGameOverMessage(dyingPlayer), getWinners(game.getPlayers(), List.of(Role.REBEL)));
                    game.enterPhase(new GameOver(game));
                    events.addAll(List.of(settlementEvent, gameOverEvent));
                    events.add(game.getGameStatusEvent("主公死亡"));
                    return events;
                } else if (haveNoOtherRebelAndTraitor()) {
                    SettlementEvent settlementEvent = new SettlementEvent(dyingPlayer);
                    GameOverEvent gameOverEvent = new GameOverEvent("主公與忠臣獲勝", getWinners(game.getPlayers(), List.of(Role.MINISTER, Role.MONARCH)));
                    game.enterPhase(new GameOver(game));
                    events.addAll(List.of(settlementEvent, gameOverEvent));
                    events.add(game.getGameStatusEvent("反賊死亡"));
                    return events;
                } else if (isREBEL(dyingPlayer)) {
                    SettlementEvent settlementEvent = new SettlementEvent(dyingPlayer);
                    Player lastDamagedPlayer = killerOf(dyingPlayer);
                    events.add(settlementEvent);
                    // 沒有傷害來源（苦肉失去體力、閃電）→ 沒有人能領擊殺反賊的獎勵；
                    // 傷害來源已死亡（群體攻擊的使用者中途被剛烈反傷致死，仍結算到底）也不能領
                    if (lastDamagedPlayer != null && !lastDamagedPlayer.isAlreadyDeath()) {
                        events.add(game.drawCardToPlayer(lastDamagedPlayer, false, 3));
                    }
                } else if (isMINISTER(dyingPlayer)) {
                    SettlementEvent settlementEvent = new SettlementEvent(dyingPlayer);
                    events.add(settlementEvent);
                    // 如果殺忠臣的玩家是主公，則主公棄掉所有的牌
                    Player killer = killerOf(dyingPlayer);
                    if (isMonarch(killer)) {
                        List<HandCard> discardCards = killer.discardAllCards();

                        String message = String.format("主公 %s 殺死忠臣 %s，棄所有的牌", killer.getGeneralName(), dyingPlayer.getGeneralName());
                        DomainEvent discardCardEvent = new DiscardEvent(discardCards, message, killer.getId());
                        game.getGraveyard().add(discardCards);

                        List<EquipmentCard> discardEquipment = killer.discardAllEquipment();
                        String messageEquipment = String.format("玩家 %s 棄裝備", killer.getGeneralName());
                        List<String> discardEquipmentIds = discardEquipment.stream().map(HandCard::getId).toList();
                        DomainEvent discardEquipmentEvent = new DiscardEquipmentEvent(killer.getId(), discardEquipmentIds, messageEquipment);
                        // 裝備牌放進棄牌堆
                        List<HandCard> discardEquipmentList = discardEquipment.stream().map(e -> (HandCard) e).toList();
                        game.getGraveyard().add(discardEquipmentList);

                        events.addAll(List.of(discardCardEvent, discardEquipmentEvent));
                        // 連營：主公棄光手牌（原本有手牌才算失去）→ 摸牌；在梟姬之前判斷
                        if (!discardCards.isEmpty()) {
                            events.addAll(SkillEngine.afterLoseHandCard(game, killer));
                        }
                        // 梟姬：主公一次棄光裝備區 → 每失去一張摸 2（N 張 → 2N 張）。
                        // 罰則本身已結算完（手牌+裝備都已進棄牌堆），摸到的牌留在手上。
                        events.addAll(SkillEngine.afterLoseEquipment(
                                game, killer, discardEquipment.size()));
                    }
                } else {
                    SettlementEvent settlementEvent = new SettlementEvent(dyingPlayer);
                    events.add(settlementEvent);
                }

                //  需要移除的 Behavior，isOneRound 要設為 true
                JudgementIfRemoveBehavior();
                // 先回到 Normal 再接回輪詢：接回時可能立刻再造成傷害（方天畫戟＋鐵騎紅色），
                // 新的瀕死要能自己進入 GeneralDying，不能被這裡事後蓋回 Normal
                game.enterPhase(new Normal(game));
                List<DomainEvent> resumeEvents = new ArrayList<>();
                resumePolling(resumeEvents);
                events.addAll(resumeEvents);
                // 輪詢有接回（問殺／問閃，或流離／護駕／鐵騎等其他詢問）→ activePlayer 已由接回的流程設定，不要蓋掉
                if (resumeEvents.isEmpty()) {
                    if (currentRound.getCurrentRoundPlayer().equals(dyingPlayer)) {
                        // 先把已結束的求桃（與害死人的殺／決鬥）移出 stack 再換人：下一位的回合開始會依 stack
                        // 判斷「有沒有人正在回應」，殘留的話判定區有牌時會停在判定階段，誰都不能操作
                        isOneRound = true;
                        game.removeCompletedBehaviors();
                        List<DomainEvent> newRoundEvent = game.goNextRound(dyingPlayer);
                        events.addAll(newRoundEvent);
                    } else {
                        currentRound.setActivePlayer(currentRound.getCurrentRoundPlayer());
                    }
                }
            } else {
                Player nextAskPlayer = game.getPlayer(findNextPlayer(reactionPlayers, playerId));
                events.add(createAskPeachEvent(nextAskPlayer, dyingPlayer));
                currentRound.setActivePlayer(nextAskPlayer);
            }
            events.add(game.getGameStatusEvent("不出牌"));
            return events;
        } else if (isPeachCard(cardId)) {

            // Player use peach card
            HandCard card = currentPlayer.playCard(cardId);
            card.effect(dyingPlayer);
            // 救援（孫權主公技）：主公孫權瀕死時其他吳勢力的桃效果 +1
            int jiuYuanExtra = com.gaas.threeKingdoms.skill.registry.SkillEngine
                    .jiuYuanExtraHeal(dyingPlayer, currentPlayer);
            for (int i = 0; i < jiuYuanExtra; i++) {
                card.effect(dyingPlayer);
            }
            game.getGraveyard().add(card);
            Round currentRound = game.getCurrentRound();
            boolean dyingPlayerIsAlive = dyingPlayer.getHealthStatus().equals(HealthStatus.ALIVE);

            // Create Domain Events
            PlayCardEvent playCardEvent = new PlayCardEvent("出牌", playerId, targetPlayerId, cardId, playType);
            PeachEvent peachEvent = new PeachEvent(targetPlayerId, originalHp, dyingPlayer.getHP());
            events.addAll(List.of(playCardEvent, peachEvent));
            if (jiuYuanExtra > 0) {
                // 多回的體力來自武將技，要讓玩家看得出來（前端紀錄直接顯示事件的 message）
                events.add(new SkillEffectEvent(JiuYuanSkill.SKILL_NAME, dyingPlayer, true, List.of(cardId), playerId,
                        String.format("%s 發動救援：桃多回復 %d 點體力", dyingPlayer.getGeneralName(), jiuYuanExtra)));
            }

            if (dyingPlayerIsAlive) {
                // Dying player is healed
                currentRound.setDyingPlayer(null);
                currentRound.setActivePlayer(currentRound.getCurrentRoundPlayer());
                game.enterPhase(new Normal(game));
                isOneRound = true;

                if (currentRound.getCurrentCard() instanceof Lightning && currentRound.getRoundPhase().equals(RoundPhase.Judgement)) {
                    // 閃電讓玩家死亡 → 被桃救回 → 回到該玩家判定階段繼續剩餘延遲錦囊判定與摸牌。
                    // 觀星 / 洛神等準備階段技能已於回合開始結算過，不可重問 → 直接接回判定；
                    // 先 pop 自己，續判（無懈詢問等）才不會壓在已完成的求桃 behavior 上。
                    // 本回合已生效的樂不思蜀由 Round.contentmentSucceededThisTurn 保留
                    game.removeCompletedBehaviors();
                    // 先補問受傷後技能（奸雄／遺計），全部回應完才繼續判定與摸牌；
                    // 有詢問時 continueJudgementAndDraw 不會往下走，由 Game#settleIdleTurn 接回
                    replayOnDamagedAfterRevival(dyingPlayer, events);
                    events.addAll(game.continueJudgementAndDraw(currentRound.getCurrentRoundPlayer(), false));
                } else {
                    // 苦肉等「救回後才摸牌」的效果
                    if (pendingDrawOnRevival > 0) {
                        events.add(game.drawCardToPlayer(dyingPlayer, false, pendingDrawOnRevival));
                    }
                    // 致命傷被救回 → replay SkillEngine.onDamaged（FAQ: 曹操可發動奸雄收造成傷害的牌）
                    // 順序：先 replay，若 JianXiong 觸發（push WaitingJX）則把 polling-resume defer
                    // 進 WaitingJX.onResolved；否則立即 emit polling-resume 事件。
                    replayOnDamagedAfterRevival(dyingPlayer, events);

                    if (!game.isTopBehaviorEmpty()
                            && game.peekTopBehavior() instanceof WaitingJianXiongResponseBehavior wjx) {
                        // JianXiong 介入：polling caller (BI / AB / Halberd) 的 resume 推到 WaitingJX 解決後
                        wjx.setOnResolved(() -> {
                            List<DomainEvent> resumeEvents = new ArrayList<>();
                            resumePolling(resumeEvents);
                            return resumeEvents;
                        });
                    } else if (deferPollingResumeToSkillAsk(dyingPlayer)) {
                        // 反饋／剛烈／遺計等受傷後技能詢問介入：輪詢的 resume 交給
                        // WaitingSkillEffectBehavior 收鏈掃描（技能結算完才問下一位），避免兩個詢問同時發出
                    } else {
                        // 一般情況（非曹操，或 JianXiong 沒觸發）— 立即 emit polling resume
                        resumePolling(events);
                    }
                }
            } else {
                events.add(createAskPeachEvent(currentPlayer, dyingPlayer));
            }
            events.add(game.getGameStatusEvent("出牌"));
            return events;
        } else {
            //TODO:怕有其他效果或殺的其他case
            return null;
        }
    }

    //TODO
    private void JudgementIfRemoveBehavior() {
        Stack<Behavior> topBehavior = game.getTopBehavior();
        IntStream.range(0, topBehavior.size())
                .mapToObj(i -> topBehavior.get(topBehavior.size() - 1 - i))
                .filter(behavior -> (behavior instanceof NormalActiveKillBehavior
                        // 方天畫戟為多目標輪詢，中間目標死亡不應自動 pop
                        && !(behavior instanceof HeavenlyDoubleHalberdKillBehavior))
                        || behavior instanceof DuelBehavior
                        || behavior instanceof BorrowedSwordBehavior)
                .findFirst()
                .ifPresent(behavior -> behavior.setIsOneRound(true));
    }

    private boolean isLastReactionPlayer(String playerId) {
        return reactionPlayers.get(reactionPlayers.size() - 1).equals(playerId);
    }

    /** 本瀕死結束 → 接回被打斷的輪詢（南蠻入侵／萬箭齊發／方天畫戟）。 */
    private void resumePolling(List<DomainEvent> events) {
        if (resumeDeferredPolling(events)) {
            return;
        }
        addAskKillEventIfCurrentBehaviorIsBarbarianInvasionBehavior(events);
        addAskDodgeEventIfCurrentBehaviorIsArrowBarrageBehavior(events);
        addAskDodgeEventIfCurrentBehaviorIsHeavenlyDoubleHalberdKillBehavior(events);
    }

    /**
     * 輪詢帶有 deferred 標記 = 受傷後技能詢問期間被本瀕死打斷（剛烈反傷使群體攻擊的使用者瀕死）：
     * 從標記的角色之後繼續問下一位，並清除標記。
     */
    private boolean resumeDeferredPolling(List<DomainEvent> events) {
        Behavior under = game.peekTopBehaviorSecondElement().orElse(null);
        if (game.isTopBehaviorEmpty() || game.peekTopBehavior() != this
                || !(under instanceof com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior compatible)
                || !compatible.isPollingCaller()) {
            return false;
        }
        String deferredReactorId = (String) under.getParam(
                com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior.PARAM_DEFERRED_ADVANCE_PLAYER_ID);
        if (deferredReactorId == null) {
            return false;
        }
        under.putParam(com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior.PARAM_DEFERRED_ADVANCE_PLAYER_ID, null);
        // 先移出 stack，接回時新疊上的詢問（無懈、流離…）才會直接疊在輪詢上
        game.getTopBehavior().remove(this);
        events.addAll(compatible.resumeJianXiongPolling(deferredReactorId));
        return true;
    }

    private void addAskKillEventIfCurrentBehaviorIsBarbarianInvasionBehavior(List<DomainEvent> events) {
        game.peekTopBehaviorSecondElement().ifPresent(secondBehavior -> {
            if (secondBehavior instanceof BarbarianInvasionBehavior barbarianInvasionBehavior) {
                if (isPollingFinishedOrCurrentReactorDead(barbarianInvasionBehavior)) return;
                // 本瀕死已結束：先移出 stack，讓接回時新疊上的 behavior（無懈、激將詢問）直接疊在輪詢上
                game.getTopBehavior().remove(DyingAskPeachBehavior.this);
                events.addAll(barbarianInvasionBehavior.resumePollingAfterDying());
            }
        });
    }

    private void addAskDodgeEventIfCurrentBehaviorIsArrowBarrageBehavior(List<DomainEvent> events) {
        game.peekTopBehaviorSecondElement().ifPresent(secondBehavior -> {
            if (secondBehavior instanceof ArrowBarrageBehavior arrowBarrageBehavior) {
                if (isPollingFinishedOrCurrentReactorDead(arrowBarrageBehavior)) return;
                // 同南蠻：先移出本瀕死，再接回輪詢
                game.getTopBehavior().remove(DyingAskPeachBehavior.this);
                events.addAll(arrowBarrageBehavior.resumePollingAfterDying());
            }
        });
    }

    /**
     * AOE 輪詢已結束、或 currentReactionPlayer 已死 → 不可 resume。
     * <p>
     * 最後一個 reactor 瀕死時 BI/AB 的 advanceAfterDamage 只設 isOneRound=true，
     * currentReactionPlayer 仍指著那個瀕死者（沒有下一位可推進）。若他沒被救回，
     * 這裡若照舊 resume 就會對死者發 AskKill/AskDodge 並把他設成 activePlayer —
     * 死人因此能繼續出牌（使用者回報「馬超被南蠻死了後變殭屍」），
     * 同時 events 帶了 ask 事件也讓外層的 goNextRound 整段被跳過，回合接不下去。
     * <p>
     * 方天畫戟版本（{@link #addAskDodgeEventIfCurrentBehaviorIsHeavenlyDoubleHalberdKillBehavior}）
     * 早已有 isOneRound 守門，此處補齊 BI/AB。
     */
    private boolean isPollingFinishedOrCurrentReactorDead(Behavior aoeBehavior) {
        if (aoeBehavior.isOneRound()) return true;
        Player currentReactor = aoeBehavior.getCurrentReactionPlayer();
        return currentReactor == null || currentReactor.isAlreadyDeath();
    }

    private void addAskDodgeEventIfCurrentBehaviorIsHeavenlyDoubleHalberdKillBehavior(List<DomainEvent> events) {
        game.peekTopBehaviorSecondElement().ifPresent(secondBehavior -> {
            if (secondBehavior instanceof HeavenlyDoubleHalberdKillBehavior halberdBehavior) {
                // 最後一個目標已處理完（isOneRound=true），不需要再問下一位
                if (halberdBehavior.isOneRound()) return;
                // halberd 在扣血進入瀕死時已將 currentReactionPlayer 推進到下一位
                // 本瀕死已結束：先移出 stack，讓接回時新疊上的 behavior（流離／鬼才詢問、鐵騎直接扣血造成的新瀕死）
                // 直接疊在 halberd 上 —— 否則新瀕死的 peekTopBehaviorSecondElement 會看到這個舊瀕死而接不回輪詢
                game.getTopBehavior().remove(DyingAskPeachBehavior.this);
                List<DomainEvent> dodgeOrEquipmentEvents = new ArrayList<>();
                halberdBehavior.askCurrentTargetDodgeOrEquipmentEffect(dodgeOrEquipmentEvents);
                events.addAll(dodgeOrEquipmentEvents);
            }
        });
    }

    private static boolean isMonarch(Player player) {
        return player != null && player.getRoleCard().getRole() == Role.MONARCH;
    }

    private static boolean isREBEL(Player dyingPlayer) {
        return dyingPlayer != null && dyingPlayer.getRoleCard().getRole().equals(Role.REBEL);
    }

    private static boolean isMINISTER(Player dyingPlayer) {
        return dyingPlayer != null && dyingPlayer.getRoleCard().getRole().equals(Role.MINISTER);
    }

    private boolean haveNoOtherRebelAndTraitor() {
        // 確認是否玩家中沒有其他反賊和內奸
        return game.getSeatingChart().getPlayers().stream()
                .noneMatch(p -> p.getRoleCard().getRole().equals(Role.REBEL) || p.getRoleCard().getRole().equals(Role.TRAITOR));
    }

    private boolean onlyTraitorsRemain() {
        return game.getSeatingChart().getPlayers().stream()
                .allMatch(p -> p.getRoleCard().getRole().equals(Role.TRAITOR));
    }

    private boolean onlyRebelRemain() {
        return game.getSeatingChart().getPlayers().stream()
                .allMatch(p -> p.getRoleCard().getRole().equals(Role.REBEL));
    }

    private List<String> getWinners(List<Player> players, List<Role> roleList) {
        return players.stream()
                .filter(player -> roleList.contains(player.getRoleCard().getRole()))
                .map(Player::getId)
                .collect(Collectors.toList());
    }

    private static String findNextPlayer(List<String> players, String currentPlayer) {
        int currentIndex = players.indexOf(currentPlayer);
        if (currentIndex != -1 && currentIndex < players.size() - 1) {
            return players.get(currentIndex + 1);
        }
        return null;
    }

    private AskPeachEvent createAskPeachEvent(Player player, Player dyingPlayer) {
        return new AskPeachEvent(player, dyingPlayer);
    }


    public void setPendingDamagePoints(int pendingDamagePoints) {
        this.pendingDamagePoints = Math.max(1, pendingDamagePoints);
    }

    public void setPendingDrawOnRevival(int pendingDrawOnRevival) {
        this.pendingDrawOnRevival = pendingDrawOnRevival;
    }

    /**
     * 擊殺者（反賊獎勵／主公殺忠臣懲罰的對象）。先依 behavior stack 推算（殺 / 決鬥 / AOE / 借刀）；
     * 推算不到時（武將技傷害，如反間）退回瀕死時記下的傷害來源。
     * 傷害來源是死者自己（閃電、苦肉）時沒有擊殺者。
     */
    private Player killerOf(Player dyingPlayer) {
        Player fromStack = game.getLastAttacker();
        // 群體攻擊的使用者中途被剛烈反傷致死：stack 上推算到的是死者自己，真正的傷害來源記在 pendingAttackerPlayerId
        if (fromStack != null && !fromStack.getId().equals(dyingPlayer.getId())) {
            return fromStack;
        }
        if (pendingAttackerPlayerId != null && !pendingAttackerPlayerId.isEmpty()
                && !pendingAttackerPlayerId.equals(dyingPlayer.getId())) {
            return game.getPlayer(pendingAttackerPlayerId);
        }
        return null;
    }

    private boolean isSkip(String playType) {
        return PlayType.SKIP.getPlayType().equals(playType);
    }

    /**
     * 救回後的受傷後技能詢問（WaitingSkillEffectBehavior）若疊在南蠻／萬箭輪詢之上：
     * 標記詢問結算後要 resume 輪詢，並在輪詢 behavior 記下「從瀕死者之後繼續」（兩者皆 BehaviorData 持久化），
     * 與一般受傷（非瀕死）時的 deferred-advance 機制相同。回傳 true 表示已 defer，caller 不可再立即問下一位。
     */
    private boolean deferPollingResumeToSkillAsk(Player dyingPlayer) {
        if (game.isTopBehaviorEmpty()
                || !(game.peekTopBehavior() instanceof WaitingSkillEffectBehavior skillAsk)
                || skillAsk.isOneRound()) {
            return false;
        }
        java.util.Stack<Behavior> stack = game.getTopBehavior();
        for (int i = stack.size() - 2; i >= 0; i--) {
            Behavior under = stack.get(i);
            if (under instanceof com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior compatible
                    && compatible.isPollingCaller()) {
                skillAsk.putParam(WaitingSkillEffectBehavior.PARAM_RESUME_POLLING, "true");
                // 已有標記 = 瀕死的是被剛烈反傷的使用者，不在輪詢名單內：保留原標記，從原本受傷的角色之後繼續
                if (under.getParam(com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior.PARAM_DEFERRED_ADVANCE_PLAYER_ID) == null) {
                    under.putParam(com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior.PARAM_DEFERRED_ADVANCE_PLAYER_ID,
                            dyingPlayer.getId());
                }
                return true;
            }
            if (!under.isOneRound()) {
                return false; // 中間隔著未完成的其他 behavior，不屬於本輪詢
            }
        }
        return false;
    }

    private void replayOnDamagedAfterRevival(Player dyingPlayer, List<DomainEvent> events) {
        Player attacker = (pendingAttackerPlayerId != null && !pendingAttackerPlayerId.isEmpty())
                ? game.getPlayer(pendingAttackerPlayerId)
                : null;

        HandCard sourceCard = null;
        if (pendingViperSpearDiscardCardIds != null && !pendingViperSpearDiscardCardIds.isEmpty()) {
            // 丈八蛇矛 / 轉化殺致命攻擊：sourceCard 是 VirtualKill；JianXiongSkill 會透過
            // DyingAskPeachBehavior 取得 pending 的棄牌 / 真實來源牌 id
            sourceCard = new VirtualKill(pendingViperSpearDiscardCardIds);
        } else if (pendingSourceCardId != null) {
            // PlayCard.findById 找不到時返 null（非 throw），用 null check 處理
            sourceCard = PlayCard.findById(pendingSourceCardId);
        }
        if (sourceCard == null) {
            // 沒有來源牌：技能傷害（反間 / 剛烈 → Game#dealSkillDamage）。
            // 有傷害來源時仍補觸發受傷後技能（反饋 / 剛烈 / 遺計；奸雄因沒有牌不觸發）。
            // 不補的情況：
            //   - 沒有傷害來源（苦肉失去體力）或來源是自己（閃電）
            if (attacker == null || attacker.equals(dyingPlayer)) {
                return;
            }
        }
        DamageContext ctx = new DamageContext(dyingPlayer, attacker, sourceCard, pendingDamagePoints);
        events.addAll(SkillEngine.onDamaged(game, ctx));
    }
}
