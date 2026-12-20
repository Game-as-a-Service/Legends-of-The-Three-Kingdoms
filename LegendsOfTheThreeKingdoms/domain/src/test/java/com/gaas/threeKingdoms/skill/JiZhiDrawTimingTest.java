package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.scrollcard.ArrowBarrage;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.SomethingForNothing;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.round.Stage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 集智時機：「當你使用非延時錦囊牌時，你可以摸一張牌」— 摸牌在錦囊結算／無懈詢問之前。
 * 使用者回報：黃月英出南蠻入侵，集智摸到無懈可擊，卻不能立刻用在這張南蠻上（替隊友擋）。
 */
public class JiZhiDrawTimingTest extends PassiveSkillTestBase {

    private static final String ACTIVE = PlayType.ACTIVE.getPlayType();
    private static final String SKIP = PlayType.SKIP.getPlayType();

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static int indexOf(List<DomainEvent> events, Class<?> type) {
        for (int i = 0; i < events.size(); i++) {
            if (type.isInstance(events.get(i))) return i;
        }
        return -1;
    }

    private static WaitForWardEvent waitForWard(List<DomainEvent> events) {
        return (WaitForWardEvent) events.stream().filter(WaitForWardEvent.class::isInstance).findFirst().orElseThrow();
    }

    @DisplayName("黃月英出南蠻，集智摸到無懈 → 對隊友的逐人結算詢問含她本人，出無懈後隊友免受南蠻")
    @Test
    public void jiZhiDrawnWardCanProtectTeammateFromOwnBarbarianInvasion() {
        Game game = createGame(General.黃月英, General.甘寧, General.甘寧, General.甘寧);
        // 牌堆頂：集智摸到無懈，出無懈時集智再摸到殺
        game.getDeck().putBackOnTop(List.of(new Ward(SSJ011), new Kill(BS8008)));
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new BarbarianInvasion(SS7007));

        List<DomainEvent> events = game.playerPlayCard("player-a", SS7007.getCardId(), "", ACTIVE);

        // 戰報順序：出牌 → 集智公告 → 集智摸牌 → 無懈詢問
        int playIdx = indexOf(events, PlayCardEvent.class);
        int skillIdx = indexOf(events, SkillEffectEvent.class);
        int drawIdx = indexOf(events, DrawCardEvent.class);
        int wardIdx = indexOf(events, WaitForWardEvent.class);
        assertTrue(playIdx >= 0 && playIdx < skillIdx && skillIdx < drawIdx && drawIdx < wardIdx,
                "順序應為 PlayCard < 集智 SkillEffect < DrawCard < WaitForWard：" + events);
        assertEquals("黃月英 發動集智，摸 1 張牌", events.get(skillIdx).getMessage());
        assertEquals(List.of(SSJ011.getCardId()), ((DrawCardEvent) events.get(drawIdx)).getCardIds());

        // Phase 1（整張牌）不問出牌者；其他人都沒無懈 → 直接進 Phase 2，對 B 的效果開無懈窗，含 A
        WaitForWardEvent wait = waitForWard(events);
        assertEquals(java.util.Set.of("player-a"), wait.getPlayerIds());
        assertEquals(List.of("player-b"), wait.getTargetPlayerIds());
        assertEquals(List.of("player-a"), game.getTopBehavior().peek().getReactionPlayers(),
                "reactionPlayers 與 WaitForWardEvent 名單一致（#127）");
        assertEquals(Stage.Wait_Accept_Ward_Effect, game.getCurrentRound().getStage());

        List<DomainEvent> wardEvents = game.playWardCard("player-a", SSJ011.getCardId(), ACTIVE);

        // 一張無懈（奇數）→ 南蠻對 B 無效，輪到 C 出殺
        assertEquals(4, b.getHP());
        AskKillEvent askKill = (AskKillEvent) wardEvents.stream()
                .filter(AskKillEvent.class::isInstance).findFirst().orElseThrow();
        assertEquals("player-c", askKill.getPlayerId());
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId());
        // 出無懈也觸發集智：手牌 = 殺 1 張
        assertEquals(1, a.getHandSize());
        assertTrue(a.getHand().getCards().stream().noneMatch(Ward.class::isInstance));
    }

    @DisplayName("南蠻逐人結算：黃月英無懈、他人反制（偶數）→ 隊友仍需出殺；Phase 1 名單不含出牌者")
    @Test
    public void counterWardOnOwnBarbarianInvasionPerTargetKeepsEffect() {
        Game game = createGame(General.黃月英, General.甘寧, General.甘寧, General.甘寧);
        game.getDeck().putBackOnTop(List.of(new Ward(SSJ011), new Kill(BS8008), new Kill(BS9009)));
        Player a = game.getPlayer("player-a");
        Player c = game.getPlayer("player-c");
        a.getHand().addCardToHand(new BarbarianInvasion(SS7007));
        c.getHand().addCardToHand(new Ward(SCQ077));

        List<DomainEvent> events = game.playerPlayCard("player-a", SS7007.getCardId(), "", ACTIVE);
        WaitForWardEvent phase1 = waitForWard(events);
        assertEquals(java.util.Set.of("player-c"), phase1.getPlayerIds(), "Phase 1 不問出牌者無懈自己整張牌");

        List<DomainEvent> skip = game.playWardCard("player-c", "", SKIP);
        WaitForWardEvent phase2 = waitForWard(skip);
        assertEquals(java.util.Set.of("player-a", "player-c"), phase2.getPlayerIds());
        assertEquals(List.of("player-b"), phase2.getTargetPlayerIds());

        List<DomainEvent> aWard = game.playWardCard("player-a", SSJ011.getCardId(), ACTIVE);
        WaitForWardEvent counter = waitForWard(aWard);
        assertEquals(java.util.Set.of("player-c"), counter.getPlayerIds(), "反制層排除剛出無懈的 A");

        List<DomainEvent> cWard = game.playWardCard("player-c", SCQ077.getCardId(), ACTIVE);
        // 兩張無懈（偶數）→ 南蠻對 B 照常，問 B 出殺
        AskKillEvent askKill = (AskKillEvent) cWard.stream()
                .filter(AskKillEvent.class::isInstance).findFirst().orElseThrow();
        assertEquals("player-b", askKill.getPlayerId());
    }

    @DisplayName("萬箭齊發逐人結算的無懈窗也含出牌者")
    @Test
    public void arrowBarragePerTargetWardIncludesUser() {
        Game game = createGame(General.黃月英, General.甘寧, General.甘寧, General.甘寧);
        game.getDeck().putBackOnTop(List.of(new Ward(SSJ011), new Kill(BS8008)));
        Player a = game.getPlayer("player-a");
        Player b = game.getPlayer("player-b");
        a.getHand().addCardToHand(new ArrowBarrage(SHA040));

        List<DomainEvent> events = game.playerPlayCard("player-a", SHA040.getCardId(), "", ACTIVE);
        WaitForWardEvent wait = waitForWard(events);
        assertEquals(java.util.Set.of("player-a"), wait.getPlayerIds());
        assertEquals(List.of("player-b"), wait.getTargetPlayerIds());

        game.playWardCard("player-a", SSJ011.getCardId(), ACTIVE);
        assertEquals(4, b.getHP());
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("無中生有 + 集智：集智先摸（牌堆頂第一張），無中生有後摸兩張")
    @Test
    public void jiZhiDrawsBeforeSomethingForNothingResolves() {
        Game game = createGame(General.黃月英, General.甘寧, General.甘寧, General.甘寧);
        game.getDeck().putBackOnTop(List.of(new Kill(BS8008), new Kill(BS9009), new Kill(BS0010)));
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new SomethingForNothing(SH7046));

        List<DomainEvent> events = game.playerPlayCard("player-a", SH7046.getCardId(), "player-a", ACTIVE);

        List<DrawCardEvent> draws = events.stream()
                .filter(DrawCardEvent.class::isInstance).map(DrawCardEvent.class::cast).toList();
        assertEquals(2, draws.size());
        assertEquals(List.of(BS8008.getCardId()), draws.get(0).getCardIds(), "集智先摸");
        assertEquals(List.of(BS9009.getCardId(), BS0010.getCardId()), draws.get(1).getCardIds());
        assertTrue(indexOf(events, SkillEffectEvent.class) < indexOf(events, SomethingForNothingEvent.class));
        assertTrue(indexOf(events, PlayCardEvent.class) < indexOf(events, SkillEffectEvent.class));
        assertEquals(3, a.getHandSize());
    }

    @DisplayName("黃月英出無中生有，集智摸到無懈 → 無中生有的無懈窗不問她（無意義的自我無懈），照常生效")
    @Test
    public void jiZhiDrawnWardDoesNotPromptOnOwnSomethingForNothing() {
        Game game = createGame(General.黃月英, General.甘寧, General.甘寧, General.甘寧);
        game.getDeck().putBackOnTop(List.of(new Ward(SSJ011), new Kill(BS8008), new Kill(BS9009)));
        Player a = game.getPlayer("player-a");
        a.getHand().addCardToHand(new SomethingForNothing(SH7046));

        List<DomainEvent> events = game.playerPlayCard("player-a", SH7046.getCardId(), "player-a", ACTIVE);

        assertTrue(events.stream().noneMatch(WaitForWardEvent.class::isInstance));
        assertEquals(3, a.getHandSize(), "集智無懈 + 無中生有 2");
        assertTrue(game.getTopBehavior().isEmpty());
    }
}
