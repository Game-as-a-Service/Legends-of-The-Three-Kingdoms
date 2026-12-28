package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.armorcard.EightDiagramTactic;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 被問要不要發動裝備時，只能回答那一件裝備。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class AskedEquipmentOnlyTest extends PassiveSkillTestBase {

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

    private static String active(Game game) {
        return game.getCurrentRound().getActivePlayer().getId();
    }

    private static void assertActionPhaseOf(Game game, String playerId) {
        assertTrue(game.isTopBehaviorEmpty(), "不應有殘留的詢問");
        assertEquals(playerId, game.getCurrentRoundPlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        assertEquals(playerId, active(game));
    }

    @DisplayName("被問八卦陣時，用自己的麒麟弓回答 → 拒絕，不會傷到別人，八卦陣照樣可以回答")
    @Test
    public void cannotAnswerWithAnotherEquipment() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        hand(game, A, new Kill(BS8008));
        game.getPlayer(B).getEquipment().setArmor(new EightDiagramTactic(ES2015));
        game.getPlayer(B).getEquipment().setWeapon(new QilinBowCard(EH5031));
        play(game, A, BS8008, B);

        assertThrows(IllegalStateException.class, () ->
                game.playerUseEquipment(B, EH5031.getCardId(), B, EquipmentPlayType.SKIP));
        assertEquals(4, game.getPlayer(B).getHP());

        game.playerUseEquipment(B, ES2015.getCardId(), B, EquipmentPlayType.SKIP);
        skip(game, B, A);
        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }

    @DisplayName("被問八卦陣時直接不出閃 → 拒絕，要先回答要不要發動")
    @Test
    public void mustAnswerTheEquipmentFirst() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        hand(game, A, new Kill(BS8008));
        game.getPlayer(B).getEquipment().setArmor(new EightDiagramTactic(ES2015));
        play(game, A, BS8008, B);

        assertThrows(IllegalStateException.class, () -> skip(game, B, A));
        assertEquals(4, game.getPlayer(B).getHP());
    }
}
