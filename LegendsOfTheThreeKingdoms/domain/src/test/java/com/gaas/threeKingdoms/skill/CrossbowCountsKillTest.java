package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 諸葛連弩不限出殺次數，但出過的殺仍計入本回合。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class CrossbowCountsKillTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    private static List<DomainEvent> play(Game game, String playerId, PlayCard card, String targetId) {
        return game.playerPlayCard(playerId, card.getCardId(), targetId, PlayType.ACTIVE.getPlayType());
    }

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    private Game withCrossbow() {
        Game game = createGame(General.甘寧, General.許褚, General.張飛, General.孫權);
        game.getPlayer(A).getEquipment().setWeapon(new RepeatingCrossbowCard(ECA066));
        hand(game, A, new Kill(BS8008), new Kill(BS9009), new Kill(BS0010), new BlackPommelCard(ES6019), new Peach(BH3029));
        return game;
    }

    @Test
    @DisplayName("裝備連弩：可以連續出殺")
    void unlimitedWhileEquipped() {
        Game game = withCrossbow();
        for (PlayCard kill : List.of(BS8008, BS9009, BS0010)) {
            play(game, A, kill, B);
            skip(game, B, A);
        }
        assertEquals(1, game.getPlayer(B).getHP());
    }

    @Test
    @DisplayName("出過殺後換成其他武器：不能再出殺，牌留在手上")
    void blockedAfterSwitchingWeapon() {
        Game game = withCrossbow();
        play(game, A, BS8008, B);
        skip(game, B, A);
        play(game, A, ES6019, A);
        assertThrows(IllegalStateException.class, () -> play(game, A, BS9009, B));
        assertTrue(game.getPlayer(A).getHand().getCard(BS9009.getCardId()).isPresent());
        assertEquals(3, game.getPlayer(B).getHP());
    }

    @Test
    @DisplayName("出過殺後才裝備連弩：可以繼續出殺")
    void equipCrossbowAfterKill() {
        Game game = createGame(General.甘寧, General.許褚, General.張飛, General.孫權);
        hand(game, A, new Kill(BS8008), new Kill(BS9009), new RepeatingCrossbowCard(ECA066), new Peach(BH3029));
        play(game, A, BS8008, B);
        skip(game, B, A);
        play(game, A, ECA066, A);
        play(game, A, BS9009, B);
        skip(game, B, A);
        assertEquals(2, game.getPlayer(B).getHP());
    }
}
