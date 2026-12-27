package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.YinYangSwordsCard;
import com.gaas.threeKingdoms.events.AskActivateYinYangSwordsEvent;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.BlackPommelCard;
import com.gaas.threeKingdoms.handcard.scrollcard.BorrowedSword;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 鐵騎判定紅色直接命中使目標瀕死，被桃救回後：這張殺已結算完，回到回合玩家的出牌階段。 */
public class TieQiDyingRescuedTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void deckTop(Game game, HandCard judgement) {
        game.setDeck(new Deck(new ArrayList<>(List.of(new Dodge(BH2028), new Dodge(BHK039), new Dodge(BD2080), judgement))));
    }

    private static void assertBackToActionPhaseOfA(Game game) {
        assertTrue(game.isTopBehaviorEmpty(), "殺已結算完，不該還有等待中的回應");
        assertEquals(A, game.getActivePlayer().getId());
        assertEquals(RoundPhase.Action, game.getCurrentRoundPhase());
        game.finishAction(A);
    }

    private static void rescue(Game game, String dying, PlayCard peach) {
        while (!game.getActivePlayer().getId().equals(dying)) {
            game.playerPlayCard(game.getActivePlayer().getId(), "", dying, PlayType.SKIP.getPlayType());
        }
        game.playerPlayCard(dying, peach.getCardId(), dying, PlayType.INACTIVE.getPlayType());
        assertEquals(1, game.getPlayer(dying).getHP());
    }

    @Test
    @DisplayName("馬超出殺、鐵騎生效")
    void killInOwnTurn() {
        Game game = createGame(General.馬超, General.關羽, General.張飛, General.甘寧);
        game.getPlayer(B).damage(3);
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008), new Peach(BH3029))));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Peach(BH4030))));
        deckTop(game, new Peach(BH6032));

        game.playerPlayCard(A, BS8008.getCardId(), B, PlayType.ACTIVE.getPlayType());
        rescue(game, B, BH4030);

        assertBackToActionPhaseOfA(game);
    }

    @Test
    @DisplayName("馬超裝備雌雄雙股劍，放棄發動後鐵騎直接命中")
    void withYinYangSwords() {
        Game game = createGame(General.馬超, General.甄姬, General.張飛, General.甘寧);
        game.getPlayer(A).getEquipment().setWeapon(new YinYangSwordsCard(ES2002));
        game.getPlayer(B).damage(3);
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008), new Peach(BH3029))));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Peach(BH4030))));
        deckTop(game, new Peach(BH6032));

        game.playerPlayCard(A, BS8008.getCardId(), B, PlayType.ACTIVE.getPlayType());
        game.playerActivateYinYangSwords(A, AskActivateYinYangSwordsEvent.Choice.SKIP);
        rescue(game, B, BH4030);

        assertBackToActionPhaseOfA(game);
    }

    @Test
    @DisplayName("借刀殺人令馬超出殺、鐵騎生效")
    void killByBorrowedSword() {
        Game game = createGame(General.甘寧, General.馬超, General.張飛, General.甘寧);
        game.getPlayer(B).getEquipment().setWeapon(new BlackPommelCard(ES6019));
        game.getPlayer(C).damage(3);
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new BorrowedSword(SCQ064), new Peach(BH3029))));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008), new Peach(BH7033))));
        game.getPlayer(C).getHand().addCardToHand(new ArrayList<>(List.of(new Peach(BH4030))));
        deckTop(game, new Peach(BH6032));

        game.playerPlayCard(A, SCQ064.getCardId(), B, PlayType.ACTIVE.getPlayType());
        game.useBorrowedSwordEffect(A, B, C);
        game.playerPlayCard(B, BS8008.getCardId(), C, PlayType.INACTIVE.getPlayType());
        rescue(game, C, BH4030);

        assertBackToActionPhaseOfA(game);
    }
}
