package com.gaas.threeKingdoms.skill.wu;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.Gender;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.trigger.ActivePhaseSkill;

import java.util.ArrayList;
import java.util.List;

/**
 * 孫尚香 (WU008) 結姻（標準版）— 出牌階段限一次：棄置兩張手牌並選擇一名已受傷的男性角色，
 * 你與其各回復 1 點體力（孫尚香自己未受傷則不回；不會超過體力上限）。
 *
 * <p>{@code targetPlayerId} = 選擇的角色，必須存活、不是自己、男性、已受傷，否則 400，且不會棄任何牌。
 *
 * <p>向下相容：舊版前端不帶 {@code targetPlayerId}。此時退回「已損失體力最多的受傷男性角色」
 * （平手取座位順序，自己下家起）；沒有受傷的男性角色則拒絕。前端全部改為帶目標後可移除此 fallback。
 */
public class JieYinSkill implements ActivePhaseSkill {

    public static final String GENERAL_ID = General.孫尚香.getGeneralId();
    public static final String SKILL_NAME = "結姻";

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
            throw new IllegalStateException("結姻 每回合限發動一次");
        }
        if (cardIds == null || cardIds.size() != 2 || cardIds.get(0).equals(cardIds.get(1))) {
            throw new IllegalArgumentException("結姻 需要棄置兩張不同的手牌");
        }
        for (String cardId : cardIds) {
            if (self.getHand().getCard(cardId).isEmpty()) {
                throw new IllegalArgumentException("結姻：手牌中沒有 " + cardId);
            }
        }

        Player target = (targetPlayerId == null || targetPlayerId.isBlank())
                ? fallbackTarget(game, self)
                : validateTarget(game, self, targetPlayerId);

        for (String cardId : cardIds) {
            HandCard discarded = self.playCard(cardId);
            game.getGraveyard().add(discarded);
        }
        game.getCurrentRound().getUsedOncePerTurnSkills().add(SKILL_NAME);

        healOne(self);
        healOne(target);

        String message = String.format("%s 發動結姻：與 %s 各回復 1 點體力",
                self.getGeneralName(), target.getGeneralName());
        List<DomainEvent> events = new ArrayList<>();
        events.add(new SkillEffectEvent(SKILL_NAME, self.getId(), true, cardIds, target.getId(), message));
        events.add(game.getGameStatusEvent(message));
        return events;
    }

    private Player validateTarget(Game game, Player self, String targetPlayerId) {
        Player target = game.getPlayers().stream()
                .filter(p -> p.getId().equals(targetPlayerId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("結姻：找不到目標角色 " + targetPlayerId));
        if (target == self) {
            throw new IllegalArgumentException("結姻：不能選擇自己");
        }
        if (target.isAlreadyDeath()) {
            throw new IllegalArgumentException("結姻：目標角色已死亡");
        }
        if (target.getGender() != Gender.MALE) {
            throw new IllegalArgumentException("結姻：只能選擇男性角色");
        }
        if (!isWounded(target)) {
            throw new IllegalArgumentException("結姻：目標角色未受傷");
        }
        return target;
    }

    /** 舊版前端（不帶 targetPlayerId）用：已損失體力最多的受傷男性角色，平手取座位順序。 */
    private Player fallbackTarget(Game game, Player self) {
        Player best = null;
        int maxLost = 0;
        Player cursor = self;
        for (int i = 0; i < game.getPlayers().size() - 1; i++) {
            cursor = game.getNextPlayer(cursor);
            if (cursor.isAlreadyDeath() || cursor.getGender() != Gender.MALE) continue;
            int lost = cursor.getBloodCard().getMaxHp() - cursor.getHP();
            if (lost > maxLost) {
                maxLost = lost;
                best = cursor;
            }
        }
        if (best == null) {
            throw new IllegalArgumentException("結姻：場上沒有已受傷的男性角色");
        }
        return best;
    }

    private static boolean isWounded(Player player) {
        return player.getHP() < player.getBloodCard().getMaxHp();
    }

    private void healOne(Player player) {
        if (isWounded(player)) {
            player.getBloodCard().setHp(player.getHP() + 1);
        }
    }
}
