package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.BountifulHarvestChooseCardEvent;
import com.gaas.threeKingdoms.events.BountifulHarvestEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.PlayCardEvent;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TARGET_PLAYER_IDS;
import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TRIGGER_PLAYER_ID;

public class BountifulHarvestBehavior extends Behavior {

    public static final String BOUNTIFUL_HARVEST_CARDS = "BOUNTIFUL_HARVEST_CARDS";
    private boolean pollingStarted = false;

    public BountifulHarvestBehavior(Game game, Player player, List<String> reactivePlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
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

        events.add(new PlayCardEvent(
                "出牌",
                behaviorPlayer.getId(),
                "",
                cardId,
                playType));

        if (game.doesAnyPlayerHaveWard(behaviorPlayer.getId())) {
            // Phase 1: Ward 可取消整個五穀豐登
            game.getCurrentRound().setStage(Stage.Wait_Accept_Ward_Effect);
            setIsOneRound(false);

            Behavior wardBehavior = new WardBehavior(
                    game, null,
                    game.whichPlayersHaveWard(behaviorPlayer.getId()).stream()
                            .map(Player::getId).collect(Collectors.toList()),
                    null, cardId, PlayType.INACTIVE.getPlayType(), card, true
            );
            wardBehavior.putParam(WARD_TRIGGER_PLAYER_ID, behaviorPlayer.getId());
            // BH 的 targetPlayerIds 包含施術者（caster），因為五穀豐登是全體效果，施術者也需要選牌
            // 這與南蠻入侵/萬箭齊發不同（它們排除施術者）
            wardBehavior.putParam(WARD_TARGET_PLAYER_IDS, new ArrayList<>(reactionPlayers));
            game.updateTopBehavior(wardBehavior);

            events.addAll(wardBehavior.playerAction());
        } else {
            // 沒人有 Ward → 直接開始輪詢
            pollingStarted = true;
            events.addAll(askNextPlayerOrWard());
        }

        events.add(game.getGameStatusEvent("發動五穀豐登"));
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
            // Phase 2 Ward even → 直接讓當前玩家選牌
            List<String> drawCardIds = (List<String>) params.get(BOUNTIFUL_HARVEST_CARDS);
            events.add(new BountifulHarvestEvent("輪到 " + currentReactionPlayer.getGeneralName() + " 選牌", currentReactionPlayer.getId(), drawCardIds));
            game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        }
        return events;
    }

    @Override
    public List<DomainEvent> doWardCancelledAction() {
        if (!pollingStarted) {
            // Phase 1: 整張五穀豐登被抵銷 → 已亮出的牌全部進棄牌堆，然後標準移除
            discardRemainingCards();
            return null;
        }
        // Phase 2: 跳過這個玩家，繼續輪詢
        List<DomainEvent> events = new ArrayList<>();
        String currentId = currentReactionPlayer.getId();
        boolean isLastPlayer = reactionPlayers.get(reactionPlayers.size() - 1).equals(currentId);

        if (isLastPlayer) {
            discardRemainingCards();
            isOneRound = true;
            game.getCurrentRound().setStage(Stage.Normal);
            game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
            return events;
        }

        currentReactionPlayer = game.getNextPlayer(currentReactionPlayer);
        events.addAll(askNextPlayerOrWard());
        return events;
    }

    private List<DomainEvent> askNextPlayerOrWard() {
        List<DomainEvent> events = new ArrayList<>();
        // Phase 2 是「錦囊對單一玩家的效果」逐人結算 — 出牌者也可無懈他人的拿牌效果，
        // 不沿用 Phase 1 的出牌者排除（使用者回報：出牌者從牌池拿到無懈後無法立即使用）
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
            List<String> drawCardIds = (List<String>) params.get(BOUNTIFUL_HARVEST_CARDS);
            events.add(new BountifulHarvestEvent("輪到 " + currentReactionPlayer.getGeneralName() + " 選牌", currentReactionPlayer.getId(), drawCardIds));
            game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        }
        return events;
    }

    @Override
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        List<String> drawCardIds = (List<String>) params.get(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS);
        drawCardIds.remove(cardId);
        currentReactionPlayer.getHand().addCardToHand(PlayCard.findById(cardId));
        List<DomainEvent> events = new ArrayList<>();
        events.add(new BountifulHarvestChooseCardEvent(currentReactionPlayer, cardId));
        currentReactionPlayer = game.getNextPlayer(currentReactionPlayer);
        game.getCurrentRound().setActivePlayer(currentReactionPlayer);

        if (isLastReactionPlayers(playerId)) {
            discardRemainingCards();
            isOneRound = true;
            game.getCurrentRound().setStage(Stage.Normal);
            game.getCurrentRound().setActivePlayer(game.getCurrentRoundPlayer());
        } else {
            events.addAll(askNextPlayerOrWard());
        }
        events.add(game.getGameStatusEvent("五穀豐登選牌"));
        return events;
    }

    /**
     * 五穀豐登結算結束時，沒被選走的亮出牌（被無懈抵銷的選牌、整張被無懈抵銷）一律置入棄牌堆，
     * 避免牌從遊戲中消失（標準版規則：剩餘的牌置入棄牌堆）。
     */
    private void discardRemainingCards() {
        List<String> remaining = (List<String>) params.get(BOUNTIFUL_HARVEST_CARDS);
        if (remaining == null || remaining.isEmpty()) {
            return;
        }
        List<HandCard> leftover = new ArrayList<>();
        for (String id : remaining) {
            leftover.add(PlayCard.findById(id));
        }
        game.getGraveyard().add(leftover);
        params.put(BOUNTIFUL_HARVEST_CARDS, new ArrayList<String>());
    }

    public boolean isLastReactionPlayers(String playerId) {
        return reactionPlayers.get(reactionPlayers.size() - 1).equals(playerId);
    }

}
