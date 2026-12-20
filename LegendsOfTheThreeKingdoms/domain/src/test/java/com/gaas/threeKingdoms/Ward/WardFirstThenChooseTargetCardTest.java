package com.gaas.threeKingdoms.Ward;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskChooseTargetCardEvent;
import com.gaas.threeKingdoms.events.DismantleEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.SnatchEvent;
import com.gaas.threeKingdoms.events.WaitForWardEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.QilinBowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import com.gaas.threeKingdoms.handcard.scrollcard.Snatch;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.skill.PassiveSkillTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static com.gaas.threeKingdoms.Utils.getEvent;
import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 順手牽羊／過河拆橋（含奇襲）標準版順序：先問無懈可擊，生效後才由使用者從目標「當下」的區域選牌。
 * <p>
 * 舊流程是出牌後立刻選牌（index 當場對應成具體的牌）、無懈鏈結束才結算：
 * 目標若在無懈鏈中打出被選中的那張牌（例如就是無懈可擊），結算時會從棄牌堆再拿一次 → 同一張牌出現兩次，
 * 目標真正剩下的牌卻沒被拿走（線上：孫權 順手牽羊 馬超 → 馬超 無懈 → 孫權 無懈 → 「孫權 偷走了 馬超 的手牌 無懈可擊」）。
 */
public class WardFirstThenChooseTargetCardTest extends PassiveSkillTestBase {

    private static final String A = "player-a";
    private static final String B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static long countCardEverywhere(Game game, String cardId) {
        long inGraveyard = game.getGraveyard().getGraveYardDeck().stream().filter(c -> c.getId().equals(cardId)).count();
        long inPlayers = game.getPlayers().stream().mapToLong(p -> Stream.of(
                        p.getHand().getCards().stream().map(HandCard::getId),
                        p.getEquipment().getAllEquipmentCards().stream().map(HandCard::getId),
                        p.getDelayScrollCardIds().stream())
                .flatMap(s -> s)
                .filter(cardId::equals)
                .count()).sum();
        return inGraveyard + inPlayers;
    }

    @Nested
    @DisplayName("順手牽羊")
    class SnatchFlow {

        @DisplayName("沒人有無懈 → 出牌當下就詢問 A 選牌（帶 B 的手牌數、裝備），還沒拿；選 index 才拿")
        @Test
        public void noWardHolder_askThenChooseHandCard() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Snatch(SS3016));
            b.getHand().addCardToHand(List.of(new Kill(BS8008), new Peach(BH3029)));
            b.getEquipment().setWeapon(new QilinBowCard(EH5031));

            List<DomainEvent> playEvents = game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());

            assertFalse(playEvents.stream().anyMatch(e -> e instanceof WaitForWardEvent));
            assertFalse(playEvents.stream().anyMatch(e -> e instanceof SnatchEvent), "還沒選牌，不能先拿");
            AskChooseTargetCardEvent ask = getEvent(playEvents, AskChooseTargetCardEvent.class).orElseThrow();
            assertEquals(AskChooseTargetCardEvent.ASK_CHOOSE_SNATCH_CARD, ask.getName());
            assertEquals(A, ask.getPlayerId());
            assertEquals(B, ask.getTargetPlayerId());
            assertEquals(SS3016.getCardId(), ask.getCardId());
            assertEquals(2, ask.getHandCardCount());
            assertEquals(List.of(EH5031.getCardId()), ask.getEquipmentCardIds());
            assertEquals(List.of(), ask.getDelayScrollCardIds());
            assertEquals(2, b.getHandSize());
            assertEquals(A, game.getActivePlayer().getId());

            List<DomainEvent> events = game.useSnatchEffect(A, B, null, 1);

            SnatchEvent snatchEvent = getEvent(events, SnatchEvent.class).orElseThrow();
            assertEquals(BH3029.getCardId(), snatchEvent.getCardId());
            assertTrue(a.getHand().getCard(BH3029.getCardId()).isPresent());
            assertEquals(1, b.getHandSize());
            assertTrue(game.isTopBehaviorEmpty());
            assertTrue(game.getGraveyard().contains(SS3016.getCardId()));
        }

        @DisplayName("無懈抵銷（奇數）→ 不詢問選牌、什麼都沒拿、順手牽羊進棄牌堆；之後再選牌 → 錯誤")
        @Test
        public void wardCancels_nothingTaken() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Snatch(SS3016));
            b.getHand().addCardToHand(List.of(new Ward(SSJ011), new Peach(BH3029)));

            List<DomainEvent> playEvents = game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());
            assertTrue(playEvents.stream().anyMatch(e -> e instanceof WaitForWardEvent), "先問無懈");
            assertFalse(playEvents.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent), "無懈結算前不能選牌");

            List<DomainEvent> events = game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());

            assertFalse(events.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));
            assertFalse(events.stream().anyMatch(e -> e instanceof SnatchEvent));
            assertEquals(0, a.getHandSize());
            assertEquals(1, b.getHandSize());
            assertTrue(game.getGraveyard().contains(SS3016.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
            assertEquals(A, game.getActivePlayer().getId());
            assertThrows(IllegalStateException.class, () -> game.useSnatchEffect(A, B, null, 0));
        }

        @DisplayName("線上 bug：B 出無懈、A 反制無懈（偶數）→ 生效後才從 B 當下的手牌選 → 拿到 B 剩下的桃，無懈不會被複製到 A 手上")
        @Test
        public void targetPlaysWardThenCountered_chooseFromCurrentHand_noDuplication() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(List.of(new Snatch(SS3016), new Ward(SCQ077)));
            // index 0 = 無懈（舊流程出牌時就選了它）
            b.getHand().addCardToHand(List.of(new Ward(SSJ011), new Peach(BH3029)));

            game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());
            game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());
            List<DomainEvent> counterEvents = game.playWardCard(A, SCQ077.getCardId(), PlayType.ACTIVE.getPlayType());

            AskChooseTargetCardEvent ask = getEvent(counterEvents, AskChooseTargetCardEvent.class).orElseThrow();
            assertEquals(1, ask.getHandCardCount(), "B 的無懈已打出，只剩一張");
            assertFalse(counterEvents.stream().anyMatch(e -> e instanceof SnatchEvent));

            List<DomainEvent> events = game.useSnatchEffect(A, B, null, 0);

            SnatchEvent snatchEvent = getEvent(events, SnatchEvent.class).orElseThrow();
            assertEquals(BH3029.getCardId(), snatchEvent.getCardId());
            assertTrue(a.getHand().getCard(BH3029.getCardId()).isPresent());
            assertTrue(a.getHand().getCard(SSJ011.getCardId()).isEmpty(), "B 打出的無懈不能出現在 A 手上");
            assertEquals(0, b.getHandSize());
            assertEquals(1, countCardEverywhere(game, SSJ011.getCardId()), "B 的無懈只存在一份（棄牌堆）");
            assertTrue(game.getGraveyard().contains(SSJ011.getCardId()));
            assertEquals(1, countCardEverywhere(game, BH3029.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
        }

        @DisplayName("生效後選裝備 → 收入 A 手牌；選判定區的牌（順手不列入）、不存在的牌、超出的 index → 錯誤且狀態不變")
        @Test
        public void chooseEquipment_andInvalidChoicesRejected() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Snatch(SS3016));
            b.getHand().addCardToHand(new Kill(BS8008));
            b.getEquipment().setWeapon(new QilinBowCard(EH5031));
            b.addDelayScrollCard(new Contentment(SH6045));

            game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());

            assertThrows(IllegalArgumentException.class, () -> game.useSnatchEffect(A, B, SH6045.getCardId(), null));
            assertThrows(IllegalArgumentException.class, () -> game.useSnatchEffect(A, B, BH3029.getCardId(), null));
            assertThrows(IllegalArgumentException.class, () -> game.useSnatchEffect(A, B, null, 1));
            assertThrows(IllegalArgumentException.class, () -> game.useSnatchEffect(A, "player-c", EH5031.getCardId(), null));

            List<DomainEvent> events = game.useSnatchEffect(A, B, EH5031.getCardId(), null);

            assertEquals(EH5031.getCardId(), getEvent(events, SnatchEvent.class).orElseThrow().getCardId());
            assertTrue(a.getHand().getCard(EH5031.getCardId()).isPresent());
            assertFalse(b.getEquipment().hasAnyEquipment());
            assertEquals(1, b.getHandSize());
            assertTrue(b.hasThisDelayScrollCard(SH6045.getCardId()));
        }

        @DisplayName("等待選牌時不能出別的牌、不能結束出牌")
        @Test
        public void awaitingChoice_blocksOtherActions() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(List.of(new Snatch(SS3016), new Kill(BS8008)));
            b.getHand().addCardToHand(new Peach(BH3029));

            game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());

            assertThrows(IllegalStateException.class,
                    () -> game.playerPlayCard(A, BS8008.getCardId(), B, PlayType.ACTIVE.getPlayType()));
            assertThrows(IllegalStateException.class, () -> game.finishAction(A));
            assertTrue(a.getHand().getCard(BS8008.getCardId()).isPresent());
        }

        @DisplayName("B 在無懈鏈中把唯一的牌（無懈）打掉、A 反制 → 生效但 B 已沒有牌 → 不詢問、錦囊結束，A 可繼續出牌")
        @Test
        public void targetHasNoCardLeftAfterWardChain_effectEndsWithoutAsk() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(List.of(new Snatch(SS3016), new Ward(SCQ077)));
            b.getHand().addCardToHand(new Ward(SSJ011));

            game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());
            game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());
            List<DomainEvent> events = game.playWardCard(A, SCQ077.getCardId(), PlayType.ACTIVE.getPlayType());

            assertFalse(events.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));
            assertFalse(events.stream().anyMatch(e -> e instanceof SnatchEvent));
            assertEquals(0, a.getHandSize(), "沒有複製 B 的無懈");
            assertEquals(1, countCardEverywhere(game, SSJ011.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
            assertEquals(A, game.getActivePlayer().getId());
        }

        @DisplayName("舊版前端相容：無懈詢問期間就送 useSnatchEffect（index 0 = B 的無懈）→ 先暫存；B 無懈、A 反制後以 B 當下的手牌結算 → 拿到桃，不複製無懈")
        @Test
        public void legacyPreselectionDuringWard_resolvedAgainstCurrentHand() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(List.of(new Snatch(SS3016), new Ward(SCQ077)));
            b.getHand().addCardToHand(List.of(new Ward(SSJ011), new Peach(BH3029)));

            game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());
            List<DomainEvent> preselectEvents = game.useSnatchEffect(A, B, "", 0);
            assertFalse(preselectEvents.stream().anyMatch(e -> e instanceof SnatchEvent), "無懈結算前不能拿");
            assertEquals(2, b.getHandSize());

            game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());
            List<DomainEvent> events = game.playWardCard(A, SCQ077.getCardId(), PlayType.ACTIVE.getPlayType());

            SnatchEvent snatchEvent = getEvent(events, SnatchEvent.class).orElseThrow();
            assertEquals(BH3029.getCardId(), snatchEvent.getCardId());
            assertFalse(events.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));
            assertTrue(a.getHand().getCard(SSJ011.getCardId()).isEmpty());
            assertEquals(1, countCardEverywhere(game, SSJ011.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
        }

        @DisplayName("孫尚香被順走裝備（無懈鏈後才選）→ 梟姬摸兩張")
        @Test
        public void xiaoJiAfterWardChain() {
            Game game = createGame(General.甘寧, General.孫尚香, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Snatch(SS3016));
            b.getEquipment().setWeapon(new QilinBowCard(EH5031));
            game.getPlayer("player-c").getHand().addCardToHand(new Ward(SSJ011));

            game.playerPlayCard(A, SS3016.getCardId(), B, PlayType.ACTIVE.getPlayType());
            List<DomainEvent> skipEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
            assertTrue(skipEvents.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));

            game.useSnatchEffect(A, B, EH5031.getCardId(), null);

            assertTrue(a.getHand().getCard(EH5031.getCardId()).isPresent());
            assertEquals(2, b.getHandSize(), "梟姬：失去裝備摸兩張");
        }
    }

    @Nested
    @DisplayName("過河拆橋")
    class DismantleFlow {

        @DisplayName("沒人有無懈 → 出牌當下詢問選牌（含判定區）；選判定區的樂不思蜀 → 進棄牌堆")
        @Test
        public void noWardHolder_chooseJudgementCard() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Dismantle(SS3003));
            b.getHand().addCardToHand(new Kill(BS8008));
            b.addDelayScrollCard(new Contentment(SH6045));

            List<DomainEvent> playEvents = game.playerPlayCard(A, SS3003.getCardId(), B, PlayType.ACTIVE.getPlayType());

            AskChooseTargetCardEvent ask = getEvent(playEvents, AskChooseTargetCardEvent.class).orElseThrow();
            assertEquals(AskChooseTargetCardEvent.ASK_CHOOSE_DISMANTLE_CARD, ask.getName());
            assertEquals(1, ask.getHandCardCount());
            assertEquals(List.of(), ask.getEquipmentCardIds());
            assertEquals(List.of(SH6045.getCardId()), ask.getDelayScrollCardIds());
            assertFalse(playEvents.stream().anyMatch(e -> e instanceof DismantleEvent));

            List<DomainEvent> events = game.useDismantleEffect(A, B, SH6045.getCardId(), null);

            assertEquals(SH6045.getCardId(), getEvent(events, DismantleEvent.class).orElseThrow().getCardId());
            assertFalse(b.hasAnyDelayScrollCard());
            assertTrue(game.getGraveyard().contains(SH6045.getCardId()));
            assertEquals(1, b.getHandSize());
            assertTrue(game.isTopBehaviorEmpty());
        }

        @DisplayName("無懈抵銷 → 不詢問選牌、什麼都沒拆")
        @Test
        public void wardCancels_nothingDiscarded() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Dismantle(SS3003));
            b.getHand().addCardToHand(List.of(new Ward(SSJ011), new Peach(BH3029)));

            game.playerPlayCard(A, SS3003.getCardId(), B, PlayType.ACTIVE.getPlayType());
            List<DomainEvent> events = game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());

            assertFalse(events.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));
            assertFalse(events.stream().anyMatch(e -> e instanceof DismantleEvent));
            assertTrue(b.getHand().getCard(BH3029.getCardId()).isPresent());
            assertTrue(game.getGraveyard().contains(SS3003.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
        }

        @DisplayName("線上 bug（拆）：B 出無懈、A 反制 → 生效後選 B 當下的 index 0 → 拆掉桃；B 的無懈在棄牌堆只有一份")
        @Test
        public void targetPlaysWardThenCountered_dismantleCurrentHand_noDuplication() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(List.of(new Dismantle(SS3003), new Ward(SCQ077)));
            b.getHand().addCardToHand(List.of(new Ward(SSJ011), new Peach(BH3029)));

            game.playerPlayCard(A, SS3003.getCardId(), B, PlayType.ACTIVE.getPlayType());
            game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());
            List<DomainEvent> counterEvents = game.playWardCard(A, SCQ077.getCardId(), PlayType.ACTIVE.getPlayType());
            assertEquals(1, getEvent(counterEvents, AskChooseTargetCardEvent.class).orElseThrow().getHandCardCount());

            List<DomainEvent> events = game.useDismantleEffect(A, B, null, 0);

            assertEquals(BH3029.getCardId(), getEvent(events, DismantleEvent.class).orElseThrow().getCardId());
            assertEquals(0, b.getHandSize(), "B 真正的牌被拆掉");
            assertTrue(game.getGraveyard().contains(BH3029.getCardId()));
            assertEquals(1, countCardEverywhere(game, SSJ011.getCardId()), "無懈不會在棄牌堆出現兩份");
        }

        @DisplayName("甘寧奇襲（黑牌當過河拆橋）也先問無懈：C skip → 才詢問選牌 → 拆裝備")
        @Test
        public void qiXiConversion_wardFirstThenChoose() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Kill(BS8008)); // 黑桃
            b.getEquipment().setWeapon(new QilinBowCard(EH5031));
            game.getPlayer("player-c").getHand().addCardToHand(new Ward(SSJ011));

            List<DomainEvent> skillEvents = game.playerUseSkillEffect(A, "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), B);
            assertTrue(skillEvents.stream().anyMatch(e -> e instanceof WaitForWardEvent), "奇襲也先問無懈");
            assertFalse(skillEvents.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));
            assertTrue(b.getEquipment().hasAnyEquipment());

            List<DomainEvent> skipEvents = game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
            AskChooseTargetCardEvent ask = getEvent(skipEvents, AskChooseTargetCardEvent.class).orElseThrow();
            assertEquals(AskChooseTargetCardEvent.ASK_CHOOSE_DISMANTLE_CARD, ask.getName());
            assertEquals(List.of(EH5031.getCardId()), ask.getEquipmentCardIds());

            game.useDismantleEffect(A, B, EH5031.getCardId(), null);

            assertFalse(b.getEquipment().hasAnyEquipment());
            assertTrue(game.getGraveyard().contains(EH5031.getCardId()));
            assertTrue(game.getGraveyard().contains(BS8008.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
        }

        @DisplayName("奇襲被無懈抵銷 → 什麼都沒拆，來源牌進棄牌堆")
        @Test
        public void qiXiConversion_cancelledByWard() {
            Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Kill(BS8008));
            b.getHand().addCardToHand(List.of(new Ward(SSJ011), new Dodge(BH2028)));

            game.playerUseSkillEffect(A, "奇襲", "DISMANTLE", List.of(BS8008.getCardId()), B);
            List<DomainEvent> events = game.playWardCard(B, SSJ011.getCardId(), PlayType.ACTIVE.getPlayType());

            assertFalse(events.stream().anyMatch(e -> e instanceof AskChooseTargetCardEvent));
            assertTrue(b.getHand().getCard(BH2028.getCardId()).isPresent());
            assertTrue(game.getGraveyard().contains(BS8008.getCardId()));
            assertTrue(game.isTopBehaviorEmpty());
        }

        @DisplayName("陸遜最後一張手牌（無懈鏈後才選）被拆 → 連營摸一張")
        @Test
        public void lianYingAfterWardChain() {
            Game game = createGame(General.甘寧, General.陸遜, General.甘寧, General.甘寧);
            Player a = game.getPlayer(A);
            Player b = game.getPlayer(B);
            a.getHand().addCardToHand(new Dismantle(SS3003));
            b.getHand().addCardToHand(new Kill(BS8008));
            game.getPlayer("player-c").getHand().addCardToHand(new Ward(SSJ011));
            game.getDeck().putBackOnTop(List.of(new Peach(BH4030)));

            game.playerPlayCard(A, SS3003.getCardId(), B, PlayType.ACTIVE.getPlayType());
            game.playWardCard("player-c", "", PlayType.SKIP.getPlayType());
            game.useDismantleEffect(A, B, null, 0);

            assertEquals(1, b.getHandSize(), "連營：失去最後一張手牌摸一張");
            assertTrue(b.getHand().getCard(BH4030.getCardId()).isPresent());
            assertTrue(game.getGraveyard().contains(BS8008.getCardId()));
        }
    }
}
