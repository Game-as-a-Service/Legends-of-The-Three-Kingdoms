package com.gaas.threeKingdoms.round;

import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.player.Player;
import lombok.Data;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;


@Data
public class Round {
    private RoundPhase roundPhase;
    private Player currentRoundPlayer;
    private Player activePlayer;
    private Player dyingPlayer;
    private HandCard currentCard;
    private boolean isShowKill;
    private Stage stage;
    // 每回合限一次的技能使用紀錄（反間 / 結姻 / 突襲）+ 仁德本回合已給牌數
    private Set<String> usedOncePerTurnSkills = new HashSet<>();
    private int renDeGivenCount = 0;
    private boolean renDeHealed = false;
    // 克己：本回合是否使用過殺（isShowKill 會被咆哮重設，不能拿來判斷）
    private boolean killPlayedThisTurn = false;
    // 樂不思蜀本回合判定生效（跳過出牌階段）。判定區可能還有閃電等後續判定（無懈詢問、瀕死求桃、鬼才）
    // 跨請求暫停，續判時不能只靠參數傳遞，否則結果會遺失（需經 RoundData 持久化）
    private boolean contentmentSucceededThisTurn = false;

    public Round (Player currentRoundPlayer) {
        this.roundPhase = RoundPhase.Judgement;
        this.currentRoundPlayer = currentRoundPlayer;
        this.activePlayer = currentRoundPlayer;
        this.stage = Stage.Normal;
    }
    public boolean isPlayedValidCard(String cardId) {
        Optional<HandCard> handCardOptional = currentRoundPlayer.getHand().getCard(cardId);
        if (handCardOptional.isEmpty()) throw new IllegalStateException("Player " + currentRoundPlayer.getId() + " have no this card: " + cardId);

        HandCard handCard = handCardOptional.get();
        if (handCard instanceof Kill && com.gaas.threeKingdoms.skill.registry.SkillEngine.isKillCountUnlimited(currentRoundPlayer)) {
            // 咆哮：使用殺無次數限制
            isShowKill = false;
        } else if (handCard instanceof Kill && currentRoundPlayer.getEquipmentWeaponCard() instanceof RepeatingCrossbowCard) {
            // 諸葛連弩：不限次數，但仍算「本回合出過殺」，之後失去或換掉連弩就不能再出殺
            isShowKill = true;
        } else if (handCard instanceof Kill && isShowKill) {
            throw new IllegalStateException("Player already played Kill Card");
        } else if (handCard instanceof Kill) {
            isShowKill = true;
        }
        if (handCard instanceof Kill) {
            // 通過次數檢查才標記（被拒絕的出殺不算「使用過殺」）
            killPlayedThisTurn = true;
        }
        return true;
    }
}
