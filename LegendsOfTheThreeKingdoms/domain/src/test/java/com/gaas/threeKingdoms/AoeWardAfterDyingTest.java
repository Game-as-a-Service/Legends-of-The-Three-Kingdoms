package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.builders.PlayerBuilder;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.scrollcard.ArrowBarrage;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.round.Stage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 使用者回報：南蠻入侵中有人瀕死，結算後直接問下一位出殺，沒有先問無懈可擊。
 * 瀕死結束後接回輪詢，要跟一般輪詢問下一位完全一樣（無懈可擊 → 防具／激將 → 殺或閃）。
 */
public class AoeWardAfterDyingTest {

    private static final String SKIP = PlayType.SKIP.getPlayType();
    private static final String ACTIVE = PlayType.ACTIVE.getPlayType();

    private Player build(String id, General general, Role role, int hp) {
        return PlayerBuilder.construct().withId(id).withBloodCard(new BloodCard(hp))
                .withGeneralCard(new GeneralCard(general)).withHealthStatus(HealthStatus.ALIVE)
                .withRoleCard(new RoleCard(role)).withHand(new Hand()).withEquipment(new Equipment()).build();
    }

    /** a 出 AOE；b 只剩 1 滴血（內奸，死了遊戲不結束）。 */
    private Game createGame(General generalC, Role roleA, Role roleC) {
        Game game = new Game();
        game.initDeck();
        game.setPlayers(asList(build("player-a", General.甘寧, roleA, 4), build("player-b", General.甘寧, Role.TRAITOR, 1),
                build("player-c", generalC, roleC, 4), build("player-d", General.關羽, Role.REBEL, 4)));
        game.setCurrentRound(new Round(game.getPlayer("player-a")));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.enterPhase(new Normal(game));
        return game;
    }

    private Game createGame() {
        return createGame(General.甘寧, Role.MONARCH, Role.MINISTER);
    }

    private void give(Game game, String playerId, HandCard card) {
        game.getPlayer(playerId).getHand().addCardToHand(card);
    }

    /** a 出 AOE 到 b 扣血瀕死；d 持有無懈時，整張牌與「對 b 的效果」兩次詢問都先放棄。 */
    private void aoeUntilBDying(Game game, HandCard aoe) {
        give(game, "player-a", aoe);
        game.playerPlayCard("player-a", aoe.getId(), "player-a", ACTIVE);
        while (game.getCurrentRound().getStage() == Stage.Wait_Accept_Ward_Effect) {
            game.playWardCard("player-d", "", SKIP);
        }
        game.playerPlayCard("player-b", "", "player-a", SKIP);
        assertEquals("GeneralDying", game.getGamePhase().getPhaseName());
    }

    /** b 的瀕死結算：被 a 的桃救回，或沒人出桃而死亡。 */
    private List<DomainEvent> settleDying(Game game, boolean saved) {
        if (saved) {
            give(game, "player-a", new Peach(BH3029));
            return game.playerPlayCard("player-a", BH3029.getCardId(), "player-b", ACTIVE);
        }
        List<DomainEvent> events = List.of();
        for (String playerId : List.of("player-a", "player-b", "player-c", "player-d")) {
            events = game.playerPlayCard(playerId, "", "player-b", SKIP);
        }
        assertTrue(game.getPlayer("player-b").isAlreadyDeath());
        return events;
    }

    private static boolean has(List<DomainEvent> events, Class<?> type) {
        return events.stream().anyMatch(type::isInstance);
    }

    private void assertAsksWardForC(Game game, List<DomainEvent> events, Class<?> askCard) {
        WaitForWardEvent ward = events.stream().filter(e -> e instanceof WaitForWardEvent)
                .map(e -> (WaitForWardEvent) e).findFirst()
                .orElseThrow(() -> new AssertionError("應先問無懈可擊：" + events));
        assertEquals(java.util.Set.of("player-d"), ward.getPlayerIds());
        assertEquals(List.of("player-c"), ward.getTargetPlayerIds());
        assertFalse(has(events, askCard), "無懈可擊問完才問出牌");
        assertEquals(Stage.Wait_Accept_Ward_Effect, game.getCurrentRound().getStage());
        assertEquals("Normal", game.getGamePhase().getPhaseName());
    }

    @DisplayName("南蠻：瀕死結算（救回／死亡）後先問無懈；沒人出 → 才問 c 出殺，之後能走完")
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void barbarianInvasion_asksWardAfterDying(boolean saved) {
        Game game = createGame();
        give(game, "player-d", new Ward(SSJ011));
        aoeUntilBDying(game, new BarbarianInvasion(SS7007));

        assertAsksWardForC(game, settleDying(game, saved), AskKillEvent.class);

        List<DomainEvent> events = game.playWardCard("player-d", "", SKIP);
        assertTrue(has(events, AskKillEvent.class));
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId());

        game.playerPlayCard("player-c", "", "player-a", SKIP);
        assertEquals(3, game.getPlayer("player-c").getHP());
        game.playWardCard("player-d", "", SKIP); // 對 d 自己的效果
        game.playerPlayCard("player-d", "", "player-a", SKIP);
        assertEquals(3, game.getPlayer("player-d").getHP());
        assertTrue(game.getTopBehavior().isEmpty());
        assertEquals("player-a", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("萬箭：瀕死結算（救回／死亡）後先問無懈；沒人出 → 才問 c 出閃，之後能走完")
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void arrowBarrage_asksWardAfterDying(boolean saved) {
        Game game = createGame();
        give(game, "player-d", new Ward(SSJ011));
        aoeUntilBDying(game, new ArrowBarrage(SHA040));

        assertAsksWardForC(game, settleDying(game, saved), AskDodgeEvent.class);

        List<DomainEvent> events = game.playWardCard("player-d", "", SKIP);
        assertTrue(has(events, AskDodgeEvent.class));
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId());

        game.playerPlayCard("player-c", "", "player-a", SKIP);
        game.playWardCard("player-d", "", SKIP);
        game.playerPlayCard("player-d", "", "player-a", SKIP);
        assertEquals(3, game.getPlayer("player-c").getHP());
        assertEquals(3, game.getPlayer("player-d").getHP());
        assertTrue(game.getTopBehavior().isEmpty());
    }

    @DisplayName("瀕死結算後出無懈 → c 不受影響，直接問 d 出殺")
    @Test
    public void wardAfterDying_protectsNextPlayer() {
        Game game = createGame();
        give(game, "player-d", new Ward(SSJ011));
        aoeUntilBDying(game, new BarbarianInvasion(SS7007));
        settleDying(game, false);

        List<DomainEvent> events = game.playWardCard("player-d", SSJ011.getCardId(), ACTIVE);

        assertEquals(4, game.getPlayer("player-c").getHP());
        assertTrue(events.stream().anyMatch(e -> e instanceof AskKillEvent k && k.getPlayerId().equals("player-d")));
        assertEquals("player-d", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("沒有人有無懈 → 瀕死結算後照舊直接問 c 出殺")
    @Test
    public void noWard_asksKillDirectly() {
        Game game = createGame();
        aoeUntilBDying(game, new BarbarianInvasion(SS7007));

        List<DomainEvent> events = settleDying(game, false);

        assertFalse(has(events, WaitForWardEvent.class));
        assertTrue(events.stream().anyMatch(e -> e instanceof AskKillEvent k && k.getPlayerId().equals("player-c")));
        assertEquals("player-c", game.getCurrentRound().getActivePlayer().getId());
    }

    @DisplayName("萬箭：瀕死結算後下一位有八卦陣 → 先問八卦陣，不是直接問閃")
    @Test
    public void arrowBarrage_asksEightDiagramAfterDying() {
        Game game = createGame();
        game.getPlayer("player-c").getEquipment().setArmor(new EightDiagramTactic(ES2015));
        aoeUntilBDying(game, new ArrowBarrage(SHA040));

        List<DomainEvent> events = settleDying(game, false);

        assertTrue(has(events, AskPlayEquipmentEffectEvent.class));
        assertFalse(has(events, AskDodgeEvent.class));
        assertEquals(Stage.Wait_Equipment_Effect, game.getCurrentRound().getStage());
    }

    @DisplayName("南蠻：瀕死結算後下一位是主公劉備 → 先問激將（關羽代出殺），之後能走完")
    @Test
    public void barbarianInvasion_asksJiJiangAfterDying() {
        Game game = createGame(General.劉備, Role.REBEL, Role.MONARCH);
        give(game, "player-d", new Kill(BS8008));
        aoeUntilBDying(game, new BarbarianInvasion(SS7007));

        List<DomainEvent> events = settleDying(game, false);

        assertTrue(events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent s && s.getSkillName().equals("激將")));
        game.playerUseSkillEffect("player-d", "激將", "ACCEPT", List.of(BS8008.getCardId()), null);
        assertEquals(4, game.getPlayer("player-c").getHP());
        assertEquals("player-d", game.getCurrentRound().getActivePlayer().getId());
        game.playerPlayCard("player-d", "", "player-a", SKIP);
        assertTrue(game.getTopBehavior().isEmpty());
    }
}
