package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.RedRabbitHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.mountscard.ShadowHorse;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.*;
import com.gaas.threeKingdoms.round.RoundPhase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 麒麟弓的請求帶錯資料時，不會把牌局弄亂。 座位 a（回合玩家）→ b → c → d，各 4 點體力。 */
public class QilinBowRequestTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c";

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

    /** a（麒麟弓）殺 b，b 不出閃 → 問 a 要不要發動麒麟弓。 */
    private Game givenAskedQilinBow(HandCard... mounts) {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new QilinBowCard(EH5031));
        hand(game, A, new Kill(BS8008));
        for (HandCard mount : mounts) {
            if (mount instanceof RedRabbitHorse horse) game.getPlayer(B).getEquipment().setMinusOne(horse);
            if (mount instanceof ShadowHorse horse) game.getPlayer(B).getEquipment().setPlusOne(horse);
        }
        play(game, A, BS8008, B);
        skip(game, B, A);
        return game;
    }

    @DisplayName("發動麒麟弓的請求帶錯對象 → 照樣以被殺的人為準：只有一匹馬就直接棄掉、扣血，結束這張殺")
    @Test
    public void targetComesFromTheKill() {
        Game game = givenAskedQilinBow(new RedRabbitHorse(EH5044));

        game.playerUseEquipment(A, EH5031.getCardId(), A, EquipmentPlayType.ACTIVE);

        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }

    @DisplayName("選馬時送出不是對方坐騎的牌、或不是被問的人 → 拒絕，詢問還在，可以重新選")
    @Test
    public void onlyTheTargetsMountCanBeChosen() {
        Game game = givenAskedQilinBow(new RedRabbitHorse(EH5044), new ShadowHorse(ES5018));
        game.playerUseEquipment(A, EH5031.getCardId(), B, EquipmentPlayType.ACTIVE);

        assertThrows(IllegalArgumentException.class, () -> game.playerChooseHorseForQilinBow(A, EH5031.getCardId()));
        assertThrows(IllegalStateException.class, () -> game.playerChooseHorseForQilinBow(C, EH5044.getCardId()));
        assertEquals(4, game.getPlayer(B).getHP());

        game.playerChooseHorseForQilinBow(A, EH5044.getCardId());
        assertEquals(3, game.getPlayer(B).getHP());
        assertNotNull(game.getPlayer(B).getEquipment().getPlusOne());
        assertActionPhaseOf(game, A);
    }

    @DisplayName("沒有在問麒麟弓時選馬 → 拒絕，不影響正在問的閃")
    @Test
    public void rejectedWhenNotAsked() {
        Game game = createGame(General.甘寧, General.甘寧, General.甘寧, General.甘寧);
        hand(game, A, new Kill(BS8008));
        play(game, A, BS8008, B);

        assertThrows(IllegalStateException.class, () -> game.playerChooseHorseForQilinBow(A, EH5044.getCardId()));

        skip(game, B, A);
        assertEquals(3, game.getPlayer(B).getHP());
        assertActionPhaseOf(game, A);
    }
}
