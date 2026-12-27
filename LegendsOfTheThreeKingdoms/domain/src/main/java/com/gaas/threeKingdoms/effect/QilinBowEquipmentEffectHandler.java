package com.gaas.threeKingdoms.effect;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.behavior.WaitingQilinBowResponseBehavior;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.handcard.EquipmentPlayType;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.WeaponCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.Stage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class QilinBowEquipmentEffectHandler extends EquipmentEffectHandler {

    public QilinBowEquipmentEffectHandler(EquipmentEffectHandler next, Game game) {
        super(next, game);
    }

    @Override
    protected boolean match(String playerId, String cardId, String targetPlayerId, EquipmentPlayType playType) {
        Player player = getPlayer(playerId);
        Optional<HandCard> card = Optional.ofNullable(player.getEquipmentWeaponCard());
        return card.filter(weaponCard -> weaponCard instanceof QilinBowCard && cardId.equals(weaponCard.getId())).isPresent();
    }

    @Override
    protected List<DomainEvent> doHandle(String playerId, String cardId, String targetPlayerId, EquipmentPlayType playType) {
        List<DomainEvent> events = new ArrayList<>();
        Round currentRound = game.getCurrentRound();
        Stage currentStage = currentRound.getStage();
        Behavior behavior = game.peekTopBehavior(); // NormalActiveKill
        if (!currentStage.equals(Stage.Wait_Equipment_Effect)) {
            throw new IllegalStateException(String.format("CurrentRound stage not Wait_Equipment_Effect but [%s]", currentStage));
        }
        if (skipEquipmentEffect(playType)) {
            events.add(new SkipEquipmentEffectEvent(playerId, cardId));
            currentRound.setStage(Stage.Normal);
            // 不發動麒麟弓 → 這張殺照常造成傷害：與一般殺走同一條路徑，
            // 裸衣加傷、瀕死求桃、受傷後技能（奸雄／反饋／剛烈／遺計）才不會漏掉
            Player damagedPlayer = game.getPlayer(behavior.getReactionPlayers().get(0));
            events.addAll(game.getDamagedEvent(damagedPlayer.getId(), behavior.getBehaviorPlayer().getId(),
                    behavior.getCardId(), behavior.getCard(), PlayType.SYSTEM_INTERNAL.getPlayType(),
                    damagedPlayer.getHP(), damagedPlayer, currentRound, Optional.of(behavior)));
            // 這張殺已結算完；瀕死時 getDamagedEvent 會設回 false，不標完成的話救回後會再問一次麒麟弓
            behavior.setIsOneRound(true);
            events.add(game.getGameStatusEvent("發動"));
            return events;
        }

        Player player = getPlayer(playerId);
        WeaponCard weaponCard = player.getEquipment().getWeapon();
        // 看的是這張殺的目標有幾匹馬，不採用請求帶的 targetPlayerId
        boolean onlyHasOneMount = game.getPlayer(behavior.getReactionPlayers().get(0)).onlyHasOneMount();
        List<DomainEvent> equipmentEvents = weaponCard.equipmentEffect(game);
        events.addAll(equipmentEvents);
        // 用作紀錄麒麟弓在遊戲內的狀態
        if (!onlyHasOneMount) {
            game.updateTopBehavior(new WaitingQilinBowResponseBehavior(game, behavior.getBehaviorPlayer(), Collections.singletonList(behavior.getBehaviorPlayer().getId()), behavior.getCurrentReactionPlayer(),
                    cardId, PlayType.SYSTEM_INTERNAL.getPlayType(), weaponCard));
        }
        events.add(game.getGameStatusEvent("發動裝備卡效果"));

        return events;

    }

    private boolean skipEquipmentEffect(EquipmentPlayType equipmentPlayType) {
        return equipmentPlayType.equals(EquipmentPlayType.SKIP);
    }

}
