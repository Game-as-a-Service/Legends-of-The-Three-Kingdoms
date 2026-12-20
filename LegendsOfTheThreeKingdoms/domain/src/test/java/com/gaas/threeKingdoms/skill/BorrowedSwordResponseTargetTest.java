package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.behavior.behavior.BorrowedSwordBehavior;
import com.gaas.threeKingdoms.behavior.behavior.NormalActiveKillBehavior;
import com.gaas.threeKingdoms.behavior.behavior.ViperSpearKillBehavior;
import com.gaas.threeKingdoms.events.AskDodgeEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 借刀殺人：A 借 B 的刀殺 C。B 出殺（實體殺 / 龍膽轉化殺 / 丈八蛇矛）的目標只能是 C，
 * 請求帶別人 → 拒絕且狀態不變；請求空白 → 以 C 為目標。
 * 座位 a → b → c → d，B 攻擊範圍內同時有 A 與 C（距離 1），所以「殺 A」純粹是目標不符而非距離不夠。
 */
public class BorrowedSwordResponseTargetTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private Game givenBAskedToKillC(General generalB, boolean viperSpear) {
        Game game = createGame(General.甘寧, generalB, General.甘寧, General.甘寧);
        Player b = game.getPlayer("player-b");
        game.getPlayer("player-a").getHand().addCardToHand(new BorrowedSword(SCK065));
        b.getEquipment().setWeapon(viperSpear ? new EighteenSpanViperSpearCard(ESQ025) : new RepeatingCrossbowCard(ECA066));
        b.getHand().addCardToHand(Arrays.asList(new Kill(BS9009), new Dodge(BH2028)));

        game.playerPlayCard("player-a", SCK065.getCardId(), "player-b", PlayType.ACTIVE.getPlayType());
        game.useBorrowedSwordEffect("player-a", "player-b", "player-c");
        assertEquals("player-b", game.getActivePlayer().getId());
        return game;
    }

    private void assertStateUnchanged(Game game) {
        Player b = game.getPlayer("player-b");
        assertTrue(game.peekTopBehavior() instanceof BorrowedSwordBehavior, "仍在等 B 回應借刀殺人");
        assertEquals("player-b", game.getActivePlayer().getId());
        assertEquals(2, b.getHandSize(), "B 的手牌不能被用掉");
        assertTrue(b.getHand().getCard(BS9009.getCardId()).isPresent());
        assertTrue(b.getHand().getCard(BH2028.getCardId()).isPresent());
        assertFalse(game.getGraveyard().contains(BS9009.getCardId()));
        assertFalse(game.getGraveyard().contains(BH2028.getCardId()));
        assertNotNull(b.getEquipmentWeaponCard(), "B 的武器還在");
        assertEquals(4, game.getPlayer("player-a").getHP());
        assertEquals(4, game.getPlayer("player-c").getHP());
    }

    private static void assertAskDodge(List<DomainEvent> events, String playerId) {
        assertTrue(events.stream().anyMatch(e -> e instanceof AskDodgeEvent d && d.getPlayerId().equals(playerId)),
                "應要求 " + playerId + " 出閃");
    }

    @DisplayName("B 用殺回應借刀殺人卻指定 A（不是 C）→ 拒絕，狀態不變；之後改殺 C 正常結算")
    @Test
    public void killResponse_wrongTarget_rejected() {
        Game game = givenBAskedToKillC(General.甘寧, false);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerPlayCard("player-b", BS9009.getCardId(), "player-a", PlayType.ACTIVE.getPlayType()));
        assertStateUnchanged(game);

        List<DomainEvent> events = game.playerPlayCard("player-b", BS9009.getCardId(), "player-c", PlayType.ACTIVE.getPlayType());
        assertAskDodge(events, "player-c");
        assertTrue(game.peekTopBehavior() instanceof NormalActiveKillBehavior);
        game.playerPlayCard("player-c", "", "player-b", PlayType.SKIP.getPlayType());
        assertEquals(3, game.getPlayer("player-c").getHP());
        assertEquals(4, game.getPlayer("player-a").getHP());
    }

    @DisplayName("B 用殺回應借刀殺人、targetPlayerId 空白 → 以 C 為目標")
    @Test
    public void killResponse_blankTarget_usesStoredAttackTarget() {
        Game game = givenBAskedToKillC(General.甘寧, false);

        List<DomainEvent> events = game.playerPlayCard("player-b", BS9009.getCardId(), "", PlayType.ACTIVE.getPlayType());

        assertAskDodge(events, "player-c");
        assertEquals(List.of("player-c"), game.peekTopBehavior().getReactionPlayers());
    }

    @DisplayName("趙雲龍膽（閃當殺）回應借刀殺人卻指定 A → 拒絕，閃留在手上")
    @Test
    public void longDanResponse_wrongTarget_rejected() {
        Game game = givenBAskedToKillC(General.趙雲, false);

        assertThrows(IllegalArgumentException.class, () ->
                game.playerUseSkillEffect("player-b", "龍膽", "KILL", List.of(BH2028.getCardId()), "player-a"));
        assertStateUnchanged(game);
    }

    @DisplayName("趙雲龍膽回應借刀殺人、targetPlayerId 為 null → 以 C 為目標")
    @Test
    public void longDanResponse_nullTarget_usesStoredAttackTarget() {
        Game game = givenBAskedToKillC(General.趙雲, false);

        List<DomainEvent> events = game.playerUseSkillEffect("player-b", "龍膽", "KILL", List.of(BH2028.getCardId()), null);

        assertAskDodge(events, "player-c");
        assertEquals(List.of("player-c"), game.peekTopBehavior().getReactionPlayers());
        assertTrue(game.getGraveyard().contains(BH2028.getCardId()));
    }

    @DisplayName("B 用丈八蛇矛回應借刀殺人卻指定 A → 拒絕，兩張手牌都還在")
    @Test
    public void viperSpearResponse_wrongTarget_rejected() {
        Game game = givenBAskedToKillC(General.甘寧, true);

        assertThrows(IllegalArgumentException.class, () -> game.playerUseViperSpearKill(
                "player-b", "player-a", List.of(BS9009.getCardId(), BH2028.getCardId())));
        assertStateUnchanged(game);

        List<DomainEvent> events = game.playerUseViperSpearKill(
                "player-b", "player-c", List.of(BS9009.getCardId(), BH2028.getCardId()));
        assertAskDodge(events, "player-c");
        assertTrue(game.peekTopBehavior() instanceof ViperSpearKillBehavior);
    }
}
