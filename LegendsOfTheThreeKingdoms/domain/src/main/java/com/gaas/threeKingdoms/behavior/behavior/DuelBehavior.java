package com.gaas.threeKingdoms.behavior.behavior;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.events.AskKillEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.DuelEvent;
import com.gaas.threeKingdoms.events.PlayCardEvent;
import com.gaas.threeKingdoms.behavior.VirtualKillResponseSource;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TARGET_PLAYER_IDS;
import static com.gaas.threeKingdoms.behavior.behavior.WardBehavior.WARD_TRIGGER_PLAYER_ID;
import static com.gaas.threeKingdoms.handcard.PlayCard.isKillCard;
import static com.gaas.threeKingdoms.handcard.PlayCard.isSkip;

public class DuelBehavior extends Behavior implements com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior {

    public DuelBehavior(Game game, Player behaviorPlayer, List<String> reactionPlayers, Player currentReactionPlayer, String cardId, String playType, HandCard card) {
        super(game, behaviorPlayer, reactionPlayers, currentReactionPlayer, cardId, playType, card, true, false, false);
    }

    @Override
    public List<DomainEvent> playerAction() {
        List<DomainEvent> events = new ArrayList<>();
        String currentReactionPlayerId = currentReactionPlayer.getId();
        playerPlayCard(behaviorPlayer, currentReactionPlayer, cardId);

        events.add(new PlayCardEvent(
                "出牌",
                behaviorPlayer.getId(),
                currentReactionPlayerId,
                cardId,
                playType));

        if (game.doesAnyPlayerHaveWard(behaviorPlayer.getId())) {
            game.getCurrentRound().setStage(Stage.Wait_Accept_Ward_Effect);
            setIsOneRound(false);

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

        events.add(game.getGameStatusEvent("發動決鬥"));

        return events;
    }

    @Override
    protected List<DomainEvent> doResponseToPlayerAction(String playerId, String targetPlayerId, String cardId, String playType) {
        // 當前操作的玩家 playerId 可能是 reactionPlayers index 0 => 第一個要出殺的人 或  reactionPlayers index 1 => 也等於 behaviorPlayer
        String otherPlayerId = reactionPlayers.stream().filter(id -> !id.equals(playerId)).findFirst().get();

        if (isSkip(playType)) {
            // 當前反應者出閃，那就是等於 reactionPlayers index (playerId) 受到傷害， reactionPlayers 另一個為攻擊者
            Player damagePlayer = game.getPlayer(playerId);
            int originalHp = damagePlayer.getHP();
            List<DomainEvent> damagedEvent = game.getDamagedEvent(playerId, otherPlayerId, cardId, card, playType, originalHp, damagePlayer, game.getCurrentRound(), Optional.of(this));
            damagedEvent.add(game.getGameStatusEvent("扣血"));
            // 有人不出殺，決鬥就結束了（瀕死時 getDamagedEvent 會設回 false）；
            // 不標完成的話，被桃救回後決鬥還留著，等一張沒有人被問到的殺 → 卡局
            isOneRound = true;
            return damagedEvent;
        } else if (isKillCard(cardId)) {
            playerPlayCardNotUpdateActivePlayer(game.getPlayer(playerId), cardId);
            return swapToOtherDuelist(playerId, otherPlayerId,
                    new PlayCardEvent("出牌", playerId, otherPlayerId, cardId, playType));
        } else {
            //TODO:怕有其他效果或殺的其他case
        }
        return null;
    }

    @Override
    public List<DomainEvent> acceptVirtualKillResponse(String playerId, String targetPlayerId, HandCard virtualKill,
                                                       List<String> discardedCardIds, VirtualKillResponseSource source) {
        // 棄牌已在 Game 層處理
        // Duel 不使用 targetPlayerId — 對手由 reactionPlayers 推導
        String otherPlayerId = reactionPlayers.stream().filter(id -> !id.equals(playerId)).findFirst().get();
        return swapToOtherDuelist(playerId, otherPlayerId,
                source.killEvent(playerId, otherPlayerId, discardedCardIds));
    }

    private List<DomainEvent> swapToOtherDuelist(String playerId, String otherPlayerId, DomainEvent killEvent) {
        List<DomainEvent> events = new ArrayList<>();
        // 換另一位 duelist 為 currentReactionPlayer
        currentReactionPlayer = game.getPlayer(otherPlayerId);
        game.getCurrentRound().setActivePlayer(currentReactionPlayer);
        events.add(killEvent);

        String gameMessage;
        if (!canRespondWithKill(currentReactionPlayer)) {
            int originalHp = currentReactionPlayer.getHP();
            List<DomainEvent> damagedEvents = game.getDamagedEvent(
                    otherPlayerId,
                    playerId,
                    "",
                    card,
                    PlayType.SKIP.getPlayType(),
                    originalHp,
                    currentReactionPlayer,
                    game.getCurrentRound(),
                    Optional.of(this));
            events.addAll(damagedEvents);
            isTargetPlayerNeedToResponse = false;
            isOneRound = true;
            gameMessage = "扣血";
        } else {
            com.gaas.threeKingdoms.skill.registry.SkillEngine.beforeAskKill(game, game.getPlayer(currentReactionPlayer.getId()), this).ifPresentOrElse(events::addAll, () -> events.add(new AskKillEvent(currentReactionPlayer)));
            gameMessage = game.getPlayer(playerId).getGeneralName() + "已出殺";
        }
        events.add(game.getGameStatusEvent(gameMessage));
        return events;
    }

    /** 殺／丈八蛇矛／激將／龍膽、武聖等轉化技任一可出殺 → 照常問殺（不能出 → 直接扣血）。 */
    private boolean canRespondWithKill(Player player) {
        return com.gaas.threeKingdoms.skill.registry.SkillEngine.canProduceKill(game, player);
    }

    @Override
    public List<DomainEvent> doBehaviorAction() {
        List<DomainEvent> events = new ArrayList<>();
        String currentReactionPlayerId = currentReactionPlayer.getId();
        events.add(new DuelEvent(behaviorPlayer.getId(), currentReactionPlayerId, cardId));
        // 判斷 currentReactionPlayer 是否有殺（或可用丈八蛇矛當殺）
        if (!canRespondWithKill(currentReactionPlayer)) {
            int originalHp = currentReactionPlayer.getHP();
            List<DomainEvent> damagedEvents = game.getDamagedEvent(
                    currentReactionPlayerId,
                    behaviorPlayer.getId(),
                    "", // 代替 A 出 skip
                    card,
                    PlayType.SKIP.getPlayType(),  // 代替 A 出 skip
                    originalHp,
                    currentReactionPlayer,
                    game.getCurrentRound(),
                    Optional.of(this));
            events.addAll(damagedEvents);
            isOneRound = true;
            isTargetPlayerNeedToResponse = false;
            System.out.println("2 currentReactionPlayer "+currentReactionPlayer.getId());
        } else {
            System.out.println("2 AskKillEvent currentReactionPlayer"+currentReactionPlayer.getId());

            com.gaas.threeKingdoms.skill.registry.SkillEngine.beforeAskKill(game, game.getPlayer(currentReactionPlayerId), this).ifPresentOrElse(events::addAll, () -> events.add(new AskKillEvent(game.getPlayer(currentReactionPlayerId))));
        }

        return events;
    }
}