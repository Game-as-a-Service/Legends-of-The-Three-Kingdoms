package com.gaas.threeKingdoms.repository.data;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.UserCommand;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.behavior.*;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.basiccard.VirtualKill;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BehaviorData {
    private static final String POLLING_STARTED = "POLLING_STARTED";
    private static final String VIPER_SPEAR_DISCARDED_CARD_IDS = "VIPER_SPEAR_DISCARDED_CARD_IDS";
    private static final String JIANXIONG_SOURCE_CARD_IDS = "JIANXIONG_SOURCE_CARD_IDS";
    private static final String HUJIA_CAOCAO_ID = "HUJIA_CAOCAO_ID";
    private static final String JIJIANG_LIUBEI_ID = "JIJIANG_LIUBEI_ID";
    private static final String JIJIANG_SHU_ORDER = "JIJIANG_SHU_ORDER";
    private static final String JIJIANG_CURRENT_INDEX = "JIJIANG_CURRENT_INDEX";
    private static final String JIJIANG_MODE = "JIJIANG_MODE";
    private static final String JIJIANG_TARGET_PLAYER_ID = "JIJIANG_TARGET_PLAYER_ID";
    private static final String SKILL_EFFECT_NAME = "SKILL_EFFECT_NAME";
    private static final String HUJIA_WEI_ORDER = "HUJIA_WEI_ORDER";
    private static final String HUJIA_CURRENT_INDEX = "HUJIA_CURRENT_INDEX";
    private static final String DYING_PENDING_SOURCE_CARD_ID = "DYING_PENDING_SOURCE_CARD_ID";
    private static final String DYING_PENDING_ATTACKER_PLAYER_ID = "DYING_PENDING_ATTACKER_PLAYER_ID";
    private static final String DYING_PENDING_VIPER_SPEAR_DISCARD_CARD_IDS = "DYING_PENDING_VIPER_SPEAR_DISCARD_CARD_IDS";
    private static final String DYING_PENDING_DRAW_ON_REVIVAL = "DYING_PENDING_DRAW_ON_REVIVAL";
    private static final String DYING_PENDING_DAMAGE_POINTS = "DYING_PENDING_DAMAGE_POINTS";

    private String behaviorName;
    private String behaviorPlayerId;
    private List<String> reactionPlayers;
    private String currentReactionPlayerId;
    private String cardId;
    private String playType;
    private boolean isTargetPlayerNeedToResponse;
    private boolean isOneRound;
    private Map<String, Object> params;

    public Behavior toDomain(Game game) {
        return createBehavior(game, behaviorName);
    }

    /**
     * 還原殺：轉化殺（武聖 / 龍膽）的 cardId 是真實來源牌（非殺），還原成帶來源牌 id 的 VirtualKill，
     * 與同一請求內的 domain 狀態一致（造成傷害、奸雄取來源牌、殺類判定仍視為殺）。
     */
    private HandCard restoreKillCard() {
        HandCard killCard = PlayCard.findById(cardId);
        if (killCard != null && !(killCard instanceof Kill)) {
            return new VirtualKill(List.of(cardId));
        }
        return killCard;
    }

    private Behavior createBehavior(Game game, String behaviorName) {
        Behavior behavior = switch (behaviorName) {
            case "BarbarianInvasionBehavior" -> {
                BarbarianInvasionBehavior barbarianInvasionBehavior = new BarbarianInvasionBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        PlayCard.findById(cardId)
                );
                if (params != null && Boolean.TRUE.equals(params.get(POLLING_STARTED))) {
                    barbarianInvasionBehavior.setPollingStarted(true);
                }
                restoreDeferredAdvanceParam(barbarianInvasionBehavior);
                yield barbarianInvasionBehavior;
            }
            case "ArrowBarrageBehavior" -> {
                ArrowBarrageBehavior arrowBarrageBehavior = new ArrowBarrageBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        PlayCard.findById(cardId)
                );
                if (params != null && Boolean.TRUE.equals(params.get(POLLING_STARTED))) {
                    arrowBarrageBehavior.setPollingStarted(true);
                }
                restoreDeferredAdvanceParam(arrowBarrageBehavior);
                yield arrowBarrageBehavior;
            }
            case "BorrowedSwordBehavior" -> {
                BorrowedSwordBehavior borrowedSwordBehavior = new BorrowedSwordBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        PlayCard.findById(cardId)
                );
                if (params != null) {
                    borrowedSwordBehavior.putParam(
                            UserCommand.BORROWED_SWORD_PLAYER_ID.name(), params.get(UserCommand.BORROWED_SWORD_PLAYER_ID.name()));
                    borrowedSwordBehavior.putParam(
                            UserCommand.BORROWED_SWORD_BORROWED_PLAYER_ID.name(), params.get(UserCommand.BORROWED_SWORD_BORROWED_PLAYER_ID.name()));
                    borrowedSwordBehavior.putParam(
                            UserCommand.BORROWED_SWORD_ATTACK_TARGET_PLAYER_ID.name(), params.get(UserCommand.BORROWED_SWORD_ATTACK_TARGET_PLAYER_ID.name()));
                }
                yield borrowedSwordBehavior;
            }
            case "DyingAskPeachBehavior" -> {
                String pendingSrcCardId = params != null ? (String) params.get(DYING_PENDING_SOURCE_CARD_ID) : null;
                String pendingAttackerId = params != null ? (String) params.get(DYING_PENDING_ATTACKER_PLAYER_ID) : null;
                @SuppressWarnings("unchecked")
                List<String> pendingViperSpearIds = params != null
                        ? (List<String>) params.get(DYING_PENDING_VIPER_SPEAR_DISCARD_CARD_IDS)
                        : null;
                DyingAskPeachBehavior dying = new DyingAskPeachBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        cardId != null ? PlayCard.findById(cardId) : null,
                        pendingSrcCardId,
                        pendingAttackerId,
                        pendingViperSpearIds
                );
                // 求桃順序（從當前回合角色起算）沿用持久化的值，不依還原當下狀態重算
                dying.restoreReactionPlayers(reactionPlayers);
                Object pendingDraw = params != null ? params.get(DYING_PENDING_DRAW_ON_REVIVAL) : null;
                if (pendingDraw instanceof Number n) {
                    dying.setPendingDrawOnRevival(n.intValue());
                }
                Object pendingPoints = params != null ? params.get(DYING_PENDING_DAMAGE_POINTS) : null;
                if (pendingPoints instanceof Number n) {
                    dying.setPendingDamagePoints(n.intValue());
                }
                yield dying;
            }
            case "EquipArmorBehavior" -> new EquipArmorBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "EquipWeaponBehavior" -> new EquipWeaponBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "MinusMountsBehavior" -> new MinusMountsBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "NormalActiveKillBehavior" -> {
                NormalActiveKillBehavior kill = new NormalActiveKillBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        restoreKillCard()
                );
                restoreKillParams(kill);
                yield kill;
            }
            case "ViperSpearKillBehavior" -> {
                @SuppressWarnings("unchecked")
                List<String> discardedCardIds = params != null
                        ? (List<String>) params.get(VIPER_SPEAR_DISCARDED_CARD_IDS)
                        : List.of();
                ViperSpearKillBehavior viperSpearKill = new ViperSpearKillBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        new VirtualKill(),
                        discardedCardIds
                );
                restoreKillParams(viperSpearKill);
                yield viperSpearKill;
            }
            case "HeavenlyDoubleHalberdKillBehavior" -> {
                HeavenlyDoubleHalberdKillBehavior halberdKill = new HeavenlyDoubleHalberdKillBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        PlayCard.findById(cardId)
                );
                restoreKillParams(halberdKill);
                // 方天畫戟也是 polling caller：受傷後技能結算完才推進輪詢
                restoreDeferredAdvanceParam(halberdKill);
                yield halberdKill;
            }
            case "PeachBehavior" -> new PeachBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "PlusMountsBehavior" -> new PlusMountsBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "WaitingQilinBowResponseBehavior" -> new WaitingQilinBowResponseBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "WaitingYinYangSwordsActivationBehavior" -> new WaitingYinYangSwordsActivationBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "WaitingYinYangSwordsResponseBehavior" -> new WaitingYinYangSwordsResponseBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "WaitingGreenDragonCrescentBladeResponseBehavior" -> new WaitingGreenDragonCrescentBladeResponseBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "WaitingStonePiercingAxeResponseBehavior" -> new WaitingStonePiercingAxeResponseBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    // 強制命中時用這張牌結算傷害，必須還原成殺
                    restoreKillCard()
            );
            case "DuelBehavior" -> new DuelBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "DismantleBehavior" -> {
                // 奇襲轉化的過河拆橋：cardId 是來源黑牌，還原成帶來源牌 id 的 Dismantle（無懈訊息、currentCard 仍是過河拆橋）
                HandCard dismantleCard = PlayCard.findById(cardId);
                if (dismantleCard != null && !(dismantleCard instanceof Dismantle)) {
                    dismantleCard = new Dismantle(PlayCard.valueOf(cardId));
                }
                DismantleBehavior dismantleBehavior = new DismantleBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        dismantleCard
                );
                restoreTargetCardPreselection(dismantleBehavior);
                yield dismantleBehavior;
            }
            case "SnatchBehavior" -> {
                SnatchBehavior snatchBehavior = new SnatchBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        PlayCard.findById(cardId)
                );
                restoreTargetCardPreselection(snatchBehavior);
                yield snatchBehavior;
            }
            case "ContentmentBehavior" -> new ContentmentBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "ContentmentJudgementBehavior" -> new ContentmentJudgementBehavior(
                    game,
                    behaviorPlayerId != null ? game.getPlayer(behaviorPlayerId) : null,
                    reactionPlayers,
                    currentReactionPlayerId != null ? game.getPlayer(currentReactionPlayerId) : null,
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "LightningJudgementBehavior" -> new LightningJudgementBehavior(
                    game,
                    behaviorPlayerId != null ? game.getPlayer(behaviorPlayerId) : null,
                    reactionPlayers,
                    currentReactionPlayerId != null ? game.getPlayer(currentReactionPlayerId) : null,
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "BountifulHarvestBehavior" -> {
                BountifulHarvestBehavior bountifulHarvestBehavior = new BountifulHarvestBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        reactionPlayers,
                        game.getPlayer(currentReactionPlayerId),
                        cardId,
                        playType,
                        PlayCard.findById(cardId)
                );
                bountifulHarvestBehavior.putParam(
                        BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS,
                        params.get(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS)
                );
                if (params != null && Boolean.TRUE.equals(params.get(POLLING_STARTED))) {
                    bountifulHarvestBehavior.setPollingStarted(true);
                }
                yield bountifulHarvestBehavior;
            }
            case "WardBehavior" -> {
                WardBehavior wardBehavior = new WardBehavior(
                        game,
                        behaviorPlayerId != null ? game.getPlayer(behaviorPlayerId) : null,
                        reactionPlayers,
                        currentReactionPlayerId != null ? game.getPlayer(currentReactionPlayerId) : null,
                        cardId,
                        playType,
                        PlayCard.findById(cardId),
                        isTargetPlayerNeedToResponse
                );
                if (params != null && params.get(WardBehavior.WARD_TRIGGER_PLAYER_ID) != null) {
                    wardBehavior.putParam(WardBehavior.WARD_TRIGGER_PLAYER_ID, params.get(WardBehavior.WARD_TRIGGER_PLAYER_ID));
                }
                if (params != null && params.get(WardBehavior.WARD_TARGET_PLAYER_IDS) != null) {
                    wardBehavior.putParam(WardBehavior.WARD_TARGET_PLAYER_IDS, params.get(WardBehavior.WARD_TARGET_PLAYER_IDS));
                }
                if (params != null && params.get(WardBehavior.WARD_INCLUDE_TRIGGER_PLAYER) != null) {
                    wardBehavior.putParam(WardBehavior.WARD_INCLUDE_TRIGGER_PLAYER, params.get(WardBehavior.WARD_INCLUDE_TRIGGER_PLAYER));
                }
                yield wardBehavior;
            }
            case "PeachGardenBehavior" -> new PeachGardenBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "SomethingForNothingBehavior" -> new SomethingForNothingBehavior(
                    game,
                    game.getPlayer(behaviorPlayerId),
                    reactionPlayers,
                    game.getPlayer(currentReactionPlayerId),
                    cardId,
                    playType,
                    PlayCard.findById(cardId)
            );
            case "WaitingJianXiongResponseBehavior" -> {
                @SuppressWarnings("unchecked")
                List<String> sourceCardIds = params != null && params.get(JIANXIONG_SOURCE_CARD_IDS) != null
                        ? (List<String>) params.get(JIANXIONG_SOURCE_CARD_IDS)
                        : (cardId != null ? List.of(cardId) : List.of());
                yield new WaitingJianXiongResponseBehavior(
                        game,
                        game.getPlayer(behaviorPlayerId),
                        sourceCardIds
                );
            }
            case "WaitingSkillEffectBehavior" -> {
                String skillName = params != null ? (String) params.get(SKILL_EFFECT_NAME) : null;
                com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior wse =
                        new com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior(
                                game, game.getPlayer(behaviorPlayerId), skillName);
                if (params != null) {
                    params.forEach((k, v) -> {
                        if (!SKILL_EFFECT_NAME.equals(k)) {
                            wse.putParam(k, v);
                        }
                    });
                }
                yield wse;
            }
            case "WaitingJiJiangResponseBehavior" -> {
                @SuppressWarnings("unchecked")
                List<String> shuOrder = params != null && params.get(JIJIANG_SHU_ORDER) != null
                        ? (List<String>) params.get(JIJIANG_SHU_ORDER) : List.of();
                int jjIndex = params != null && params.get(JIJIANG_CURRENT_INDEX) != null
                        ? ((Number) params.get(JIJIANG_CURRENT_INDEX)).intValue() : 0;
                String liuBeiId = params != null && params.get(JIJIANG_LIUBEI_ID) != null
                        ? (String) params.get(JIJIANG_LIUBEI_ID) : behaviorPlayerId;
                WaitingJiJiangResponseBehavior.Mode jjMode = params != null && params.get(JIJIANG_MODE) != null
                        ? WaitingJiJiangResponseBehavior.Mode.valueOf((String) params.get(JIJIANG_MODE))
                        : WaitingJiJiangResponseBehavior.Mode.ASK_KILL;
                String jjTarget = params != null ? (String) params.get(JIJIANG_TARGET_PLAYER_ID) : null;
                yield new com.gaas.threeKingdoms.behavior.behavior.WaitingJiJiangResponseBehavior(
                        game, game.getPlayer(liuBeiId), shuOrder, jjIndex, jjMode, jjTarget);
            }
            case "WaitingHuJiaResponseBehavior" -> {
                @SuppressWarnings("unchecked")
                List<String> weiOrder = params != null && params.get(HUJIA_WEI_ORDER) != null
                        ? (List<String>) params.get(HUJIA_WEI_ORDER)
                        : List.of();
                int currentIndex = params != null && params.get(HUJIA_CURRENT_INDEX) != null
                        ? ((Number) params.get(HUJIA_CURRENT_INDEX)).intValue()
                        : 0;
                String caoCaoId = params != null && params.get(HUJIA_CAOCAO_ID) != null
                        ? (String) params.get(HUJIA_CAOCAO_ID)
                        : behaviorPlayerId;
                yield new com.gaas.threeKingdoms.behavior.behavior.WaitingHuJiaResponseBehavior(
                        game,
                        game.getPlayer(caoCaoId),
                        weiOrder,
                        currentIndex
                );
            }
            default -> throw new RuntimeException("Unknown behavior name: " + behaviorName);
        };
        behavior.setIsOneRound(isOneRound);
        behavior.setIsTargetPlayerNeedToResponse(isTargetPlayerNeedToResponse);
        return behavior;
    }


    /**
     * AOE polling caller 的 deferred-advance 標記（反饋/剛烈詢問鏈收斂後 resume 輪詢用，
     * issue #165/#221）— toDomain 逐 key 還原，漏掉會在跨 request 時 resume 失效（#209 同型）。
     */
    private void restoreDeferredAdvanceParam(Behavior behavior) {
        String key = com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior.PARAM_DEFERRED_ADVANCE_PLAYER_ID;
        if (params != null && params.get(key) != null) {
            behavior.putParam(key, params.get(key));
        }
    }

    /**
     * 順手牽羊／過河拆橋：舊版前端在無懈詢問期間送來的暫存選擇（手牌 index / cardId），
     * 生效時才結算 — 跨請求（出無懈）要還原（#209 同型）。
     */
    private void restoreTargetCardPreselection(TargetAreaCardScrollBehavior behavior) {
        if (params == null) {
            return;
        }
        Object index = params.get(TargetAreaCardScrollBehavior.PARAM_PRESELECTED_HAND_CARD_INDEX);
        if (index instanceof Number n) {
            behavior.putParam(TargetAreaCardScrollBehavior.PARAM_PRESELECTED_HAND_CARD_INDEX, n.intValue());
        }
        Object preselectedCardId = params.get(TargetAreaCardScrollBehavior.PARAM_PRESELECTED_CARD_ID);
        if (preselectedCardId != null) {
            behavior.putParam(TargetAreaCardScrollBehavior.PARAM_PRESELECTED_CARD_ID, preselectedCardId);
        }
    }

    /**
     * 殺系 behavior（普通殺／丈八蛇矛／方天畫戟）的跨請求狀態：鐵騎結果、流離轉移標記、
     * 已對流離作出決定的目標。雌雄雙股劍、鬼才暫停、流離放棄後 resume 都要讀（#209 同型）。
     */
    private void restoreKillParams(NormalActiveKillBehavior kill) {
        if (params == null) {
            return;
        }
        for (String key : List.of(NormalActiveKillBehavior.PARAM_TIEQI_SUCCESS,
                NormalActiveKillBehavior.PARAM_LIULI_REDIRECTED,
                NormalActiveKillBehavior.PARAM_LIULI_DECIDED_TARGET)) {
            if (params.get(key) != null) {
                kill.putParam(key, params.get(key));
            }
        }
    }

    public static BehaviorData fromDomain(Behavior behavior) {
        Map<String, Object> params = new HashMap<>(behavior.getParams());
        if (behavior instanceof ArrowBarrageBehavior ab) {
            params.put(POLLING_STARTED, ab.isPollingStarted());
        } else if (behavior instanceof BarbarianInvasionBehavior bi) {
            params.put(POLLING_STARTED, bi.isPollingStarted());
        } else if (behavior instanceof BountifulHarvestBehavior bh) {
            params.put(POLLING_STARTED, bh.isPollingStarted());
        } else if (behavior instanceof ViperSpearKillBehavior vs) {
            params.put(VIPER_SPEAR_DISCARDED_CARD_IDS, vs.getDiscardedCardIds());
        } else if (behavior instanceof WaitingJianXiongResponseBehavior jx) {
            params.put(JIANXIONG_SOURCE_CARD_IDS, jx.getSourceCardIds());
        } else if (behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior wse) {
            params.put(SKILL_EFFECT_NAME, wse.getSkillName());
        } else if (behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingJiJiangResponseBehavior jiJiang) {
            params.put(JIJIANG_LIUBEI_ID, jiJiang.getLiuBeiPlayerId());
            params.put(JIJIANG_SHU_ORDER, jiJiang.getShuOrder());
            params.put(JIJIANG_CURRENT_INDEX, jiJiang.getCurrentIndex());
            params.put(JIJIANG_MODE, jiJiang.getMode().name());
            if (jiJiang.getTargetPlayerId() != null) {
                params.put(JIJIANG_TARGET_PLAYER_ID, jiJiang.getTargetPlayerId());
            }
        } else if (behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingHuJiaResponseBehavior huJia) {
            params.put(HUJIA_CAOCAO_ID, huJia.getCaoCaoPlayerId());
            params.put(HUJIA_WEI_ORDER, huJia.getWeiOrder());
            params.put(HUJIA_CURRENT_INDEX, huJia.getCurrentIndex());
        } else if (behavior instanceof DyingAskPeachBehavior dying) {
            if (dying.getPendingSourceCardId() != null) {
                params.put(DYING_PENDING_SOURCE_CARD_ID, dying.getPendingSourceCardId());
            }
            if (dying.getPendingAttackerPlayerId() != null) {
                params.put(DYING_PENDING_ATTACKER_PLAYER_ID, dying.getPendingAttackerPlayerId());
            }
            if (dying.getPendingViperSpearDiscardCardIds() != null) {
                params.put(DYING_PENDING_VIPER_SPEAR_DISCARD_CARD_IDS, dying.getPendingViperSpearDiscardCardIds());
            }
            if (dying.getPendingDrawOnRevival() > 0) {
                params.put(DYING_PENDING_DRAW_ON_REVIVAL, dying.getPendingDrawOnRevival());
            }
            if (dying.getPendingDamagePoints() > 1) {
                params.put(DYING_PENDING_DAMAGE_POINTS, dying.getPendingDamagePoints());
            }
        }
        return BehaviorData.builder()
                .behaviorName(behavior.getClass().getSimpleName())
                .behaviorPlayerId(
                        Optional.ofNullable(behavior.getBehaviorPlayer())
                                .map(Player::getId)
                                .orElse(null))
                .reactionPlayers(behavior.getReactionPlayers())
                .currentReactionPlayerId(
                        Optional.ofNullable(behavior.getCurrentReactionPlayer())
                                .map(Player::getId)
                                .orElse(null))
                .cardId(behavior.getCardId())
                .playType(behavior.getPlayType())
                .isTargetPlayerNeedToResponse(behavior.isTargetPlayerNeedToResponse())
                .isOneRound(behavior.isOneRound())
                .params(params)
                .build();
    }
}
