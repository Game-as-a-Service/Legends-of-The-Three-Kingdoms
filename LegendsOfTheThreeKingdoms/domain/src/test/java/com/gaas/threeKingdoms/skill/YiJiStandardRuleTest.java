package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior;
import com.gaas.threeKingdoms.events.AskKillEvent;
import com.gaas.threeKingdoms.events.AskSkillEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.GameStatusEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.skill.wei.YiJiSkill;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 遺計（標準版）：每受到 1 點傷害，可觀看牌堆頂兩張並交給任意角色（可分給兩人、可給自己）。
 * 座位 a（劉備，回合主）→ b（郭嘉）→ c（甘寧）→ d（孫權）。
 * Deck 為 stack：{@code new Deck(List.of(x, y))} 的堆頂是 y。
 */
public class YiJiStandardRuleTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static final String TOP1 = BH2028.getCardId(); // 堆頂第 1 張
    private static final String TOP2 = BH3029.getCardId(); // 堆頂第 2 張

    private Game givenGuoJiaHitByKill() {
        Game game = createGame(General.劉備, General.郭嘉, General.甘寧, General.孫權);
        game.getPlayer("player-a").getHand().addCardToHand(new Kill(BS8008));
        game.setDeck(new Deck(List.of(new Kill(BS9009), new Dismantle(SS3003), new Peach(BH3029), new Dodge(BH2028))));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        damageEvents = game.playerPlayCard("player-b", "", "player-a", PlayType.SKIP.getPlayType());
        return game;
    }

    private List<DomainEvent> damageEvents;

    private static AskSkillEffectEvent yiJiAsk(List<DomainEvent> events) {
        return events.stream().filter(e -> e instanceof AskSkillEffectEvent a && "遺計".equals(a.getSkillName()))
                .map(e -> (AskSkillEffectEvent) e).findFirst().orElse(null);
    }

    private static List<String> handIds(Game game, String playerId) {
        return game.getPlayer(playerId).getHand().getCards().stream().map(HandCard::getId).toList();
    }

    private static String lastStatusMessage(List<DomainEvent> events) {
        return events.stream().filter(e -> e instanceof GameStatusEvent).map(DomainEvent::getMessage)
                .reduce((x, y) -> y).orElse(null);
    }

    private List<DomainEvent> distribute(Game game, List<String> cardIds, List<String> recipients) {
        return game.playerUseSkillEffect("player-b", "遺計", "DISTRIBUTE", cardIds, null, recipients);
    }

    @DisplayName("受 1 點傷：第 1 段 options = ACCEPT/SKIP；ACCEPT 只觀看（牌仍在堆頂）並問分牌，dataCardIds = 堆頂兩張")
    @Test
    public void acceptPeeksTopTwoAndAsksDistribute() {
        Game game = givenGuoJiaHitByKill();
        AskSkillEffectEvent first = yiJiAsk(damageEvents);
        assertNotNull(first, "受殺傷後問遺計：" + damageEvents);
        assertEquals(List.of("ACCEPT", "SKIP"), first.getOptions());
        assertTrue(first.getDataCardIds().isEmpty(), "第 1 段還沒觀看");
        WaitingSkillEffectBehavior waiting = assertInstanceOf(WaitingSkillEffectBehavior.class, game.peekTopBehavior());
        assertEquals("遺計", waiting.getSkillName());

        List<DomainEvent> events = game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);

        AskSkillEffectEvent ask = yiJiAsk(events);
        assertNotNull(ask, "ACCEPT 後要問分牌：" + events);
        assertEquals(List.of(TOP1, TOP2), ask.getDataCardIds());
        assertEquals(List.of("DISTRIBUTE"), ask.getOptions());
        assertEquals("player-b", ask.getPlayerId());
        assertEquals(4, game.getDeck().size(), "只觀看，牌仍在牌堆");
        assertEquals(0, game.getPlayer("player-b").getHandSize());
        assertEquals("player-b", game.getCurrentRound().getActivePlayer().getId());
        String publicMessage = lastStatusMessage(events);
        assertFalse(publicMessage.contains(TOP1) || publicMessage.contains("閃") || publicMessage.contains("桃"),
                "公開訊息不可透露牌面：" + publicMessage);
    }

    @DisplayName("兩張都交給自己")
    @Test
    public void distributeBothToSelf() {
        Game game = givenGuoJiaHitByKill();
        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);

        List<DomainEvent> events = distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-b"));

        assertEquals(List.of(TOP1, TOP2), handIds(game, "player-b"));
        assertEquals(2, game.getDeck().size());
        assertTrue(game.isTopBehaviorEmpty());
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId(), "結算後回到出牌者");
        assertEquals("郭嘉 發動遺計：將 2 張牌交給 郭嘉", lastStatusMessage(events));
    }

    @DisplayName("分給兩人：一張給甘寧、一張給自己；每位接收者一則 SkillEffectEvent（dataCardIds = 給他的牌）")
    @Test
    public void distributeSplitBetweenTwoPlayers() {
        Game game = givenGuoJiaHitByKill();
        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);

        List<DomainEvent> events = distribute(game, List.of(TOP2, TOP1), List.of("player-c", "player-b"));

        assertEquals(List.of(TOP2), handIds(game, "player-c"));
        assertEquals(List.of(TOP1), handIds(game, "player-b"));
        List<SkillEffectEvent> effects = events.stream().filter(e -> e instanceof SkillEffectEvent)
                .map(e -> (SkillEffectEvent) e).toList();
        assertEquals(2, effects.size());
        assertEquals("player-c", effects.get(0).getDataPlayerId());
        assertEquals(List.of(TOP2), effects.get(0).getDataCardIds());
        assertEquals("player-b", effects.get(1).getDataPlayerId());
        assertEquals(List.of(TOP1), effects.get(1).getDataCardIds());
        assertEquals("郭嘉 發動遺計：將 2 張牌交給 甘寧、郭嘉", lastStatusMessage(events));
        assertTrue(game.isTopBehaviorEmpty());
    }

    @DisplayName("兩張都給同一名其他角色（targetPlayerIds 或只帶 targetPlayerId）")
    @Test
    public void distributeBothToOneOtherPlayer() {
        Game game = givenGuoJiaHitByKill();
        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        distribute(game, List.of(TOP1, TOP2), List.of("player-d", "player-d"));
        assertEquals(List.of(TOP1, TOP2), handIds(game, "player-d"));
        assertEquals(0, game.getPlayer("player-b").getHandSize());

        Game game2 = givenGuoJiaHitByKill();
        game2.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        List<DomainEvent> events = game2.playerUseSkillEffect("player-b", "遺計", "DISTRIBUTE", List.of(TOP1, TOP2), "player-a");
        assertEquals(List.of(TOP1, TOP2), handIds(game2, "player-a"));
        assertEquals("郭嘉 發動遺計：將 2 張牌交給 劉備", lastStatusMessage(events));
    }

    @DisplayName("SKIP：不觀看、不拿牌，牌堆不變")
    @Test
    public void skip() {
        Game game = givenGuoJiaHitByKill();

        List<DomainEvent> events = game.playerUseSkillEffect("player-b", "遺計", "SKIP", null, null);

        assertNull(yiJiAsk(events));
        assertEquals(4, game.getDeck().size());
        assertEquals(0, game.getPlayer("player-b").getHandSize());
        assertTrue(game.isTopBehaviorEmpty());
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("受 2 點傷：問兩次；第一次 SKIP 只放棄那一次，第二次仍可觀看分牌")
    @Test
    public void twoDamagePointsAskTwice_skipOnlyAffectsThatPoint() {
        Game game = createGame(General.劉備, General.郭嘉, General.甘寧, General.孫權);
        game.setDeck(new Deck(List.of(new Peach(BH3029), new Dodge(BH2028))));

        List<DomainEvent> damage = game.dealSkillDamage(game.getPlayer("player-a"), game.getPlayer("player-b"), 2);
        assertEquals(2, game.getPlayer("player-b").getHP());
        AskSkillEffectEvent first = yiJiAsk(damage);
        assertNotNull(first, "受傷後問遺計：" + damage);
        assertEquals(List.of("ACCEPT", "SKIP"), first.getOptions());

        List<DomainEvent> afterSkip = game.playerUseSkillEffect("player-b", "遺計", "SKIP", null, null);
        AskSkillEffectEvent second = yiJiAsk(afterSkip);
        assertNotNull(second, "第 2 點傷害還要再問一次：" + afterSkip);
        assertEquals(List.of("ACCEPT", "SKIP"), second.getOptions());
        assertEquals("player-b", game.getCurrentRound().getActivePlayer().getId());
        assertEquals(1, game.getTopBehavior().size(), "上一輪 waiting 已被取代，不殘留");

        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        List<DomainEvent> done = distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-c"));

        assertNull(yiJiAsk(done), "兩次都問完，不再詢問");
        assertEquals(List.of(TOP1), handIds(game, "player-b"));
        assertEquals(List.of(TOP2), handIds(game, "player-c"));
        assertTrue(game.isTopBehaviorEmpty());
    }

    @DisplayName("受 2 點傷：兩次都發動，共觀看並分出 4 張")
    @Test
    public void twoDamagePointsBothAccepted() {
        Game game = createGame(General.劉備, General.郭嘉, General.甘寧, General.孫權);
        game.setDeck(new Deck(List.of(new Kill(BS9009), new Dismantle(SS3003), new Peach(BH3029), new Dodge(BH2028))));
        game.dealSkillDamage(game.getPlayer("player-a"), game.getPlayer("player-b"), 2);

        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        List<DomainEvent> afterFirst = distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-b"));
        assertEquals(List.of("ACCEPT", "SKIP"), yiJiAsk(afterFirst).getOptions(), "第 2 次詢問");

        List<DomainEvent> peek2 = game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        assertEquals(List.of(SS3003.getCardId(), BS9009.getCardId()), yiJiAsk(peek2).getDataCardIds());
        distribute(game, List.of(SS3003.getCardId(), BS9009.getCardId()), List.of("player-d", "player-d"));

        assertEquals(2, game.getPlayer("player-b").getHandSize());
        assertEquals(2, game.getPlayer("player-d").getHandSize());
        assertEquals(0, game.getDeck().size());
        assertTrue(game.isTopBehaviorEmpty());
    }

    @DisplayName("不合法的分牌一律拒絕，且不動任何牌、仍停在分牌詢問")
    @Test
    public void invalidDistributeRejectedWithoutStateChange() {
        Game game = givenGuoJiaHitByKill();
        game.getPlayer("player-d").setHealthStatus(HealthStatus.DEATH);
        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);

        List<Runnable> invalid = List.of(
                () -> distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-d")),        // 已死亡
                () -> distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-x")),        // 不存在
                () -> distribute(game, List.of(TOP1, SS3003.getCardId()), List.of("player-b", "player-b")), // 非觀看的牌
                () -> distribute(game, List.of(TOP1, TOP1), List.of("player-b", "player-b")),        // 重複
                () -> distribute(game, List.of(TOP1), List.of("player-b")),                          // 少一張
                () -> distribute(game, List.of(TOP1, TOP2), List.of("player-b")),                    // 接收者數不符
                () -> game.playerUseSkillEffect("player-b", "遺計", "DISTRIBUTE", List.of(TOP1, TOP2), null), // 沒指定接收者
                () -> game.playerUseSkillEffect("player-b", "遺計", "FOO", List.of(TOP1, TOP2), "player-b"));
        for (Runnable call : invalid) {
            assertThrows(IllegalArgumentException.class, call::run);
            assertEquals(0, game.getPlayer("player-b").getHandSize());
            assertEquals(0, game.getPlayer("player-c").getHandSize());
            assertEquals(4, game.getDeck().size());
            WaitingSkillEffectBehavior waiting = assertInstanceOf(WaitingSkillEffectBehavior.class, game.peekTopBehavior());
            assertEquals(YiJiSkill.STAGE_DISTRIBUTE, waiting.getParam(YiJiSkill.PARAM_STAGE));
        }

        distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-c"));
        assertEquals(List.of(TOP1), handIds(game, "player-b"));
        assertEquals(List.of(TOP2), handIds(game, "player-c"));
    }

    @DisplayName("第 1 段不接受 targetPlayerIds；其他技能的詢問也一樣拒絕 targetPlayerIds")
    @Test
    public void targetPlayerIdsRejectedOutsideDistribute() {
        Game game = givenGuoJiaHitByKill();
        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null, List.of("player-c")));
        assertEquals(4, game.getDeck().size());

        Game fanKui = createGame(General.劉備, General.司馬懿, General.甘寧, General.孫權);
        fanKui.getPlayer("player-a").getHand().addCardToHand(List.of(new Kill(BS8008), new Peach(BH4030)));
        fanKui.playerPlayCard("player-a", BS8008.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        fanKui.playerPlayCard("player-b", "", "player-a", PlayType.SKIP.getPlayType());
        assertThrows(IllegalArgumentException.class, () ->
                fanKui.playerUseSkillEffect("player-b", "反饋", "ACCEPT", List.of("0"), null, List.of("player-c")));
    }

    @DisplayName("舊前端相容：第 1 段 GIVE 視同發動；第 2 段 ACCEPT → 兩張給郭嘉、GIVE+target → 兩張給該角色")
    @Test
    public void legacyChoicesStillProgress() {
        Game game = givenGuoJiaHitByKill();
        List<DomainEvent> peek = game.playerUseSkillEffect("player-b", "遺計", "GIVE", null, "player-c");
        assertEquals(List.of("DISTRIBUTE"), yiJiAsk(peek).getOptions());
        game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        assertEquals(List.of(TOP1, TOP2), handIds(game, "player-b"));
        assertTrue(game.isTopBehaviorEmpty());

        Game game2 = givenGuoJiaHitByKill();
        game2.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        game2.playerUseSkillEffect("player-b", "遺計", "GIVE", null, "player-c");
        assertEquals(List.of(TOP1, TOP2), handIds(game2, "player-c"));
        assertTrue(game2.isTopBehaviorEmpty());
    }

    @DisplayName("牌堆只剩 1 張且棄牌堆為空：只觀看並分出 1 張")
    @Test
    public void shortDeckPeeksWhatIsLeft() {
        Game game = createGame(General.劉備, General.郭嘉, General.甘寧, General.孫權);
        game.setDeck(new Deck(List.of(new Dodge(BH2028))));
        game.dealSkillDamage(game.getPlayer("player-a"), game.getPlayer("player-b"), 1);

        List<DomainEvent> peek = game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        assertEquals(List.of(TOP1), yiJiAsk(peek).getDataCardIds());
        distribute(game, List.of(TOP1), List.of("player-c"));
        assertEquals(List.of(TOP1), handIds(game, "player-c"));
        assertTrue(game.isTopBehaviorEmpty());
    }

    @DisplayName("牌堆不足兩張：先把棄牌堆洗回再觀看（同摸牌）")
    @Test
    public void shortDeckRefreshesFromGraveyard() {
        Game game = createGame(General.劉備, General.郭嘉, General.甘寧, General.孫權);
        game.setDeck(new Deck(List.of(new Dodge(BH2028))));
        game.getGraveyard().add(List.of(new Peach(BH3029)));
        game.dealSkillDamage(game.getPlayer("player-a"), game.getPlayer("player-b"), 1);

        List<DomainEvent> peek = game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        List<String> peeked = yiJiAsk(peek).getDataCardIds();
        assertEquals(2, peeked.size());
        distribute(game, peeked, List.of("player-b", "player-b"));
        assertEquals(2, game.getPlayer("player-b").getHandSize());
    }

    @DisplayName("南蠻輪詢中 1 血郭嘉瀕死被救回 → 補問遺計（兩段）→ 分完牌才問下一位出殺")
    @Test
    public void revivalInBarbarianInvasionAsksYiJiThenResumes() {
        Game game = createGame(General.甘寧, General.郭嘉, General.甘寧, General.甘寧);
        game.getPlayer("player-b").getBloodCard().setHp(1);
        game.getPlayer("player-a").getHand().addCardToHand(List.of(new BarbarianInvasion(SS7007)));
        game.getPlayer("player-c").getHand().addCardToHand(List.of(new Peach(BH4030)));
        game.setDeck(new Deck(List.of(new Peach(BH3029), new Dodge(BH2028))));

        game.playerPlayCard("player-a", SS7007.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());
        game.playerPlayCard("player-b", "", "player-a", PlayType.SKIP.getPlayType());   // 1 → 0 瀕死
        game.playerPlayCard("player-a", "", "player-b", PlayType.SKIP.getPlayType());   // 求桃從當前回合角色 a 開始
        game.playerPlayCard("player-b", "", "player-b", PlayType.SKIP.getPlayType());   // 自己不出桃
        List<DomainEvent> revived = game.playerPlayCard("player-c", BH4030.getCardId(), "player-b",
                PlayType.ACTIVE.getPlayType());

        assertEquals(1, game.getPlayer("player-b").getHP());
        assertNotNull(yiJiAsk(revived), "救回後補問遺計：" + revived);
        assertTrue(revived.stream().noneMatch(e -> e instanceof AskKillEvent), "遺計結算前不能先問下一位：" + revived);

        List<DomainEvent> peek = game.playerUseSkillEffect("player-b", "遺計", "ACCEPT", null, null);
        assertTrue(peek.stream().noneMatch(e -> e instanceof AskKillEvent), "還在等分牌：" + peek);

        List<DomainEvent> done = distribute(game, List.of(TOP1, TOP2), List.of("player-b", "player-d"));
        assertTrue(done.stream().anyMatch(e -> e instanceof AskKillEvent k && k.getPlayerId().equals("player-c")),
                "分牌結算後繼續問 c：" + done);
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId());

        game.playerPlayCard("player-c", "", "player-a", PlayType.SKIP.getPlayType());
        List<DomainEvent> last = game.playerPlayCard("player-d", "", "player-a", PlayType.SKIP.getPlayType());
        assertTrue(last.stream().noneMatch(e -> e instanceof AskKillEvent));
        assertTrue(game.isTopBehaviorEmpty());
    }
}
