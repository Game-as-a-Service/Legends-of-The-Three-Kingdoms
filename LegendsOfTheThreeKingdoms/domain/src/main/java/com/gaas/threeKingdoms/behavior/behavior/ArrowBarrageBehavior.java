package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.HuJiaCompatibleAskDodgeBehavior;
import com.gaas.threeKingdoms.events.AskDodgeEvent;
import com.gaas.threeKingdoms.events.AskPlayEquipmentEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.PlayCardEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Stage;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.behavior.behavior.NormalActiveKillBehavior.isEquipmentHasSpecialEffect;
import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TARGET_PLAYER_IDS;
import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TRIGGER_PLAYER_ID;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;

public class ArrowBarrageBehavior extends Behavior
        implements com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior,
                   HuJiaCompatibleAskDodgeBehavior {

    @Override
    public boolean isPollingCaller() {
        return true;
    }

    private boolean pollingStarted = false;

    public ArrowBarrageBehavior(Game game, Player player, List<String> reactivePlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, player, reactivePlayers, currentReactionPlayer, cardId, playType, card, true, false, false);
    }

    public boolean isPollingStarted() {
        return pollingStarted;
    }

    public void setPollingStarted(boolean pollingStarted) {
        this.pollingStarted = pollingStarted;
    }

    @Override
    public List<DomainEvent> playerAction() {
        List<DomainEvent> events = new ArrayList<>();
        playerPlayCard(behaviorPlayer, currentReactionPlayer, cardId);

        events.add(new PlayCardEvent("出牌", behaviorPlayer.getId(), "", cardId, playType));

        if (game.doesAnyPlayerHaveWard(behaviorPlayer.getId())) {
            // Phase 1: Ward 可取消整個萬箭齊發
            game.getCurrentRound().setStage(Stage.Wait_Accept_Ward_Effect);
            setIsOneRound(false);

            Behavior wardBehavior = new WardBehavior(
                    game, null,
                    game.whichPlayersHaveWard(behaviorPlayer.getId()).stream()
                            .map(Player::getId).collect(Collectors.toList()),
                    null, cardId, PlayType.INACTIVE.getPlayType(), card, true
            );
            wardBehavior.putParam(WARD_TRIGGER_PLAYER_ID, behaviorPlayer.getId());
            wardBehavior.putParam(WARD_TARGET_PLAYER_IDS, new ArrayList<>(reactionPlayers));
            game.updateTopBehavior(wardBehavior);

            events.addAll(wardBehavior.playerAction());
        } else {
            // 沒人有 Ward → 直接開始輪詢
            pollingStarted = true;
            events.addAll(askNextPlayerOrWard());
        }

        events.add(game.getGameStatusEvent("發動萬箭齊發"));
        return events;
    }

    @Override
    public List<DomainEvent> doBehaviorAction() {
        List<DomainEvent> events = new ArrayList<>();
        if (!pollingStarted) {
            // Phase 1 Ward even → 開始輪詢第一個玩家
            pollingStarted = true;
            events.addAll(askNextPlayerOrWard());
        } else {
            // Phase 2 Ward even → 問當前玩家出閃（需檢查裝備）
            Player targetPlayer = game.getPlayer(currentReactionPlayer.getId());
            if (isEquipmentHasSpecialEffect(targetPlayer)) {
                game.getCurrentRound().setStage(Stage.Wait_Equipment_Effect);
                events.add(new AskPlayEquipmentEffectEvent(targetPlayer.getId(), targetPlayer.getEquipment().getArmor(), List.of(targetPlayer.getId())));
            } else {
                emitAskDodgeOrHuJia(events, targetPlayer);
            }
            game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        }
        return events;
    }

    @Override
    public List<DomainEvent> doWardCancelledAction() {
        if (!pollingStarted) {
            return null; // Phase 1: 標準移除
        }
        // Phase 2: 跳過這個玩家，繼續輪詢
        List<DomainEvent> events = new ArrayList<>();
        Player next = nextAliveReactorAfter(currentReactionPlayer.getId());

        if (next == null) {
            isOneRound = true;
            game.getCurrentRound().setStage(Stage.Normal);
            game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
            return events;
        }

        currentReactionPlayer = next;
        events.addAll(askNextPlayerOrWard());
        return events;
    }

    private List<DomainEvent> askNextPlayerOrWard() {
        List<DomainEvent> events = new ArrayList<>();
        // Phase 2 是「錦囊對單一目標的效果」逐人結算 — 出牌者也可無懈（如萬箭齊發擋下對隊友的效果；
        // 集智摸到的無懈也能立即用）。Phase 1（整張牌）維持排除出牌者，不問她無懈自己整張牌。
        if (game.doesAnyPlayerHaveWard()) {
            game.getCurrentRound().setStage(Stage.Wait_Accept_Ward_Effect);
            setIsOneRound(false);

            Behavior wardBehavior = new WardBehavior(
                    game, null,
                    game.whichPlayersHaveWard().stream()
                            .map(Player::getId).collect(Collectors.toList()),
                    null, cardId, PlayType.INACTIVE.getPlayType(), card, true
            );
            wardBehavior.putParam(WARD_TRIGGER_PLAYER_ID, behaviorPlayer.getId());
            wardBehavior.putParam(WardBehavior.WARD_INCLUDE_TRIGGER_PLAYER, "true");
            wardBehavior.putParam(WARD_TARGET_PLAYER_IDS, List.of(currentReactionPlayer.getId()));
            game.updateTopBehavior(wardBehavior);

            events.addAll(wardBehavior.playerAction());
        } else {
            game.getCurrentRound().setStage(Stage.Normal);
            Player targetPlayer = game.getPlayer(currentReactionPlayer.getId());
            if (isEquipmentHasSpecialEffect(targetPlayer)) {
                game.getCurrentRound().setStage(Stage.Wait_Equipment_Effect);
                events.add(new AskPlayEquipmentEffectEvent(targetPlayer.getId(), targetPlayer.getEquipment().getArmor(), List.of(targetPlayer.getId())));
            } else {
                emitAskDodgeOrHuJia(events, targetPlayer);
            }
            game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        }
        return events;
    }

    @Override
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {

        if (isSkip(playType)) {
            int originalHp = currentReactionPlayer.getHP();
            List<DomainEvent> damagedEvent = game.getDamagedEvent(playerId, behaviorPlayer.getId(), cardId, card, playType, originalHp, currentReactionPlayer, game.getCurrentRound(), Optional.of(this));

            // 偵測 JianXiong 介入：若 WaitingJX 在 stack 頂，把 polling-advance 註冊為
            // callback，等 JianXiong 解決後再執行（避免覆蓋 activePlayer 與打亂 stack）
            if (!game.isTopBehaviorEmpty()
                    && game.peekTopBehavior() instanceof WaitingJianXiongResponseBehavior wjx) {
                wjx.setOnResolved(() -> advanceAfterDamage(playerId));
                // 立即補上 GameStatusEvent — PlayCardPresenter 會 require；polling-advance 才 defer
                List<DomainEvent> events = new ArrayList<>(damagedEvent);
                String message = game.getGamePhase().getPhaseName().equals("GeneralDying")
                        ? "扣血已瀕臨死亡" : "扣血但還活著";
                events.add(game.getGameStatusEvent(message));
                return events;
            }

            // 偵測反饋/剛烈等 OnDamagedSkill 介入（WaitingSkillEffectBehavior + resume flag）：
            // polling-advance defer 到 WaitingSkillEffectBehavior.resolveChoice 的收鏈掃描；
            // 待推進的 reactor 記在自己的 param（reload-safe）
            if (!game.isTopBehaviorEmpty()
                    && game.peekTopBehavior() instanceof WaitingSkillEffectBehavior wse
                    && "true".equals(wse.getParam(WaitingSkillEffectBehavior.PARAM_RESUME_POLLING))) {
                putParam(PARAM_DEFERRED_ADVANCE_PLAYER_ID, playerId);
                List<DomainEvent> events = new ArrayList<>(damagedEvent);
                String message = game.getGamePhase().getPhaseName().equals("GeneralDying")
                        ? "扣血已瀕臨死亡" : "扣血但還活著";
                events.add(game.getGameStatusEvent(message));
                return events;
            }

            List<DomainEvent> events = new ArrayList<>(damagedEvent);
            events.addAll(advanceAfterDamage(playerId));
            return events;
        } else if (isDodgeCard(cardId)) {
            playerPlayCardNotUpdateActivePlayer(game.getPlayer(playerId), cardId);
            List<DomainEvent> events = new ArrayList<>();
            Player next = nextAliveReactorAfter(playerId);
            boolean isLastPlayer = next == null;
            if (isLastPlayer) {
                isOneRound = true;
                game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
            } else {
                currentReactionPlayer = next;
                game.getCurrentRound().setActivePlayer(currentReactionPlayer);
            }
            events.add(game.getGameStatusEvent(game.getPlayer(playerId).getGeneralName() + "出閃"));
            // 回應萬箭的閃「對象」固定是萬箭使用者；不採用前端帶的 targetPlayerId
            events.add(new PlayCardEvent("出牌", playerId, behaviorPlayer.getId(), cardId, playType));
            if (!isLastPlayer) {
                events.addAll(askNextPlayerOrWard());
            }
            return events;
        } else {
            // 非閃且非可轉化牌（傾國/龍膽已在 Game.playerPlayCard 攔截）— 明確報錯，
            // 不再回 null 造成前端卡住（issue #229）
            throw new IllegalArgumentException(
                    "被詢問出閃時只能出閃、skip 或發動轉化技（傾國/龍膽）：" + cardId);
        }
    }

    /**
     * 瀕死求桃結算完（救回或死亡）接回輪詢：扣血進瀕死時 currentReactionPlayer 已推進到下一位，
     * 這裡照一般輪詢問他（無懈可擊 → 防具 → 護駕 → 閃），不可直接問閃。
     */
    public List<DomainEvent> resumePollingAfterDying() {
        game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        return isInReactionPlayers(currentReactionPlayer.getId()) ? askNextPlayerOrWard() : new ArrayList<>();
    }

    public boolean isInReactionPlayers(String playerId) {
        return reactionPlayers.contains(playerId);
    }

    /**
     * 依 reactionPlayers 列表順序找 playerId 之後第一個存活 reactor；null = 沒有了。
     * 不可用座位 getNextPlayer：目標免疫技會把玩家從列表排除（同南蠻的跳人/亂序修正）。
     */
    private Player nextAliveReactorAfter(String playerId) {
        int idx = reactionPlayers.indexOf(playerId);
        for (int i = idx + 1; i < reactionPlayers.size(); i++) {
            Player candidate = game.getPlayer(reactionPlayers.get(i));
            if (!candidate.isAlreadyDeath()) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * AskDodge 前先讓 SkillEngine 介入（護駕等）。
     */
    private void emitAskDodgeOrHuJia(List<DomainEvent> events, Player targetPlayer) {
        Optional<List<DomainEvent>> intercepted = SkillEngine.beforeAskDodge(game, targetPlayer, this);
        if (intercepted.isPresent()) {
            events.addAll(intercepted.get());
        } else {
            events.add(new AskDodgeEvent(targetPlayer));
        }
    }

    /**
     * 八卦陣判定成功（視為 dodgedPlayerId 出閃）→ 與出閃同樣推進輪詢：
     * 下一位依 reactionPlayers 順序（跳過死者／免疫者）；問的順序同一般輪詢（第二階段無懈 → 防具 → 護駕 → 閃）。
     * 必須推進 currentReactionPlayer —— 下一位不出閃時扣血對象取自它（否則會扣到前一位）；
     * 沒有下一位 → 萬箭結算完畢。
     */
    public List<DomainEvent> advanceAfterEightDiagramDodge(String dodgedPlayerId) {
        Player next = nextAliveReactorAfter(dodgedPlayerId);
        if (next == null) {
            isOneRound = true;
            game.getCurrentRound().setStage(Stage.Normal);
            game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
            return new ArrayList<>();
        }
        isOneRound = false;
        currentReactionPlayer = next;
        return askNextPlayerOrWard();
    }

    @Override
    public List<DomainEvent> acceptDodgeFromHuJia(String dodgedPlayerId, String weiPlayerId, String dodgeCardId) {
        // dodge 已在 WaitingHuJia 中由 Wei 棄入墓地；這裡推進 polling
        List<DomainEvent> events = new ArrayList<>();
        Player next = nextAliveReactorAfter(dodgedPlayerId);
        boolean isLastPlayer = next == null;
        if (isLastPlayer) {
            isOneRound = true;
            game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
        } else {
            currentReactionPlayer = next;
            game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        }
        events.add(game.getGameStatusEvent(game.getPlayer(dodgedPlayerId).getGeneralName() + "出閃"));
        events.add(new PlayCardEvent("出牌", weiPlayerId, "", dodgeCardId, PlayType.ACTIVE.getPlayType()));
        if (!isLastPlayer) {
            events.addAll(askNextPlayerOrWard());
        }
        return events;
    }

    /**
     * 受傷後的 polling-advance 邏輯（推進到下個 reactor / 結束 polling）。
     * 抽出以便 JianXiong 介入時 defer 為 callback；正常路徑直接在 doResponseToPlayerAction
     * 內呼叫。
     */
    @Override
    public List<DomainEvent> resumeJianXiongPolling(String damagedPlayerId) {
        // issue #209：reload 後 onResolved 遺失時的 resume 路徑
        return advanceAfterDamage(damagedPlayerId);
    }

    private List<DomainEvent> advanceAfterDamage(String playerId) {
        Player next = nextAliveReactorAfter(playerId);

        List<DomainEvent> events = new ArrayList<>();
        if (!game.getGamePhase().getPhaseName().equals("GeneralDying")) {
            if (next == null) {
                isOneRound = true;
                game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
            } else {
                isOneRound = false;
                currentReactionPlayer = next;
                game.getCurrentRound().setActivePlayer(currentReactionPlayer);
            }
            events.add(game.getGameStatusEvent("扣血但還活著"));
            if (next != null) {
                events.addAll(askNextPlayerOrWard());
            }
        } else {
            events.add(game.getGameStatusEvent("扣血已瀕臨死亡"));
            if (next == null) {
                isOneRound = true;
            } else {
                // 瀕死 resume hook 讀取 currentReactionPlayer；先推進到下一位
                currentReactionPlayer = next;
            }
        }
        return events;
    }
}
