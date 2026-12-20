package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.round.RoundPhase;

import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.scrollcard.Duel;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 玩家看到的遊戲訊息要寫武將名，不是帳號 id（使用者回報「請問 YangJun 要否要出閃」）。
 * 事件 data 的 playerId 照舊是 id。
 */
public class GameMessageUsesGeneralNameTest {

    private Game givenGame() {
        Game game = new Game();
        game.initDeck();
        Player a = build("player-a", General.甘寧, Role.MONARCH);
        Player b = build("player-b", General.夏侯惇, Role.MINISTER);
        Player c = build("player-c", General.馬超, Role.REBEL);
        Player d = build("player-d", General.黃蓋, Role.TRAITOR);
        game.setPlayers(asList(a, b, c, d));
        game.setCurrentRound(new Round(a));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.enterPhase(new Normal(game));
        return game;
    }

    @DisplayName("問閃、技能詢問、技能放棄的預設訊息都寫武將名")
    @Test
    public void askDodgeAndSkillMessagesUseGeneralName() {
        Game game = givenGame();
        game.getPlayer("player-a").getHand().addCardToHand(List.of(new Kill(BS8008)));

        // 甘寧 對 夏侯惇 出殺 → 問夏侯惇出閃
        List<DomainEvent> events = game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        AskDodgeEvent askDodge = find(events, AskDodgeEvent.class);
        assertEquals("player-b", askDodge.getPlayerId());
        assertEquals("請問 夏侯惇 要否要出閃", askDodge.getMessage());

        // 夏侯惇 不出閃 → 扣血 → 問是否發動剛烈
        events = game.playerPlayCard("player-b", "", "player-a", PlayType.SKIP.getPlayType());
        AskSkillEffectEvent askGangLie = find(events, AskSkillEffectEvent.class);
        assertEquals("player-b", askGangLie.getPlayerId());
        assertEquals("剛烈：詢問 夏侯惇 是否發動", askGangLie.getMessage());

        // 放棄剛烈 → SkillEffectEvent 預設訊息
        events = game.playerUseSkillEffect("player-b", "剛烈", "SKIP", null, null);
        SkillEffectEvent skip = find(events, SkillEffectEvent.class);
        assertEquals("player-b", skip.getPlayerId());
        assertEquals("剛烈：夏侯惇 放棄", skip.getMessage());
    }

    @DisplayName("決鬥問殺的訊息寫武將名")
    @Test
    public void askKillMessageUsesGeneralName() {
        Game game = givenGame();
        game.getPlayer("player-a").getHand().addCardToHand(List.of(new Duel(SSA001)));
        game.getPlayer("player-c").getHand().addCardToHand(List.of(new Kill(BS9009))); // 有殺可出才會被問

        List<DomainEvent> events = game.playerPlayCard("player-a", SSA001.getCardId(), "player-c", PlayType.ACTIVE.getPlayType());
        AskKillEvent askKill = find(events, AskKillEvent.class);
        assertEquals("player-c", askKill.getPlayerId());
        assertEquals("請問 馬超 要否要出殺", askKill.getMessage());
    }

    @DisplayName("摸牌訊息寫武將名")
    @Test
    public void drawCardMessageUsesGeneralName() {
        Game game = givenGame();
        DomainEvent draw = game.drawCardToPlayer(game.getPlayer("player-d"), false, 2);
        assertEquals("玩家 黃蓋 抽了 2 張牌", draw.getMessage());
    }

    private static <T extends DomainEvent> T find(List<DomainEvent> events, Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).findFirst()
                .orElseThrow(() -> new AssertionError("missing " + type.getSimpleName() + " in " + events));
    }

    private static Player build(String id, General general, Role role) {
        return PlayerBuilder.construct().withId(id)
                .withBloodCard(new BloodCard(4))
                .withGeneralCard(new GeneralCard(general))
                .withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(role))
                .withHand(new Hand()).withEquipment(new Equipment()).build();
    }
}
