package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskJianXiongEffectEvent;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 結算途中牌堆剛好用完、棄牌堆洗回時，還在結算的牌不能一起被洗走。 */
public class JianXiongReshuffleTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c", D = "player-d";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static void hand(Game game, String playerId, HandCard... cards) {
        game.getPlayer(playerId).getHand().addCardToHand(new ArrayList<>(List.of(cards)));
    }

    private static List<DomainEvent> skip(Game game, String playerId, String targetId) {
        return game.playerPlayCard(playerId, "", targetId, PlayType.SKIP.getPlayType());
    }

    private static void assertCaoCaoCanTake(Game game, List<DomainEvent> events, String caoCao, String cardId) {
        assertTrue(events.stream().anyMatch(e -> e instanceof AskJianXiongEffectEvent), "曹操要被問奸雄");
        game.playerUseJianXiongEffect(caoCao, AskJianXiongEffectEvent.Choice.ACCEPT);
        assertTrue(game.getPlayer(caoCao).getHand().getCard(cardId).isPresent());
        assertFalse(game.getGraveyard().contains(cardId));
    }

    @Test
    @DisplayName("馬超鐵騎判定時牌堆用完：命中後曹操仍可以拿走這張殺")
    void killDuringTieQiJudgement() {
        Game game = createGame(General.馬超, General.曹操, General.張飛, General.甘寧);
        hand(game, A, new Kill(BS8008));
        game.setDeck(new Deck(new ArrayList<>()));
        game.getGraveyard().add(new ArrayList<>(List.of(new Peach(BH3029), new Peach(BH4030), new Dodge(BH2028))));

        List<DomainEvent> events = game.playerPlayCard(A, BS8008.getCardId(), B, PlayType.ACTIVE.getPlayType());

        assertEquals(3, game.getPlayer(B).getHP(), "鐵騎判定紅色，直接命中");
        assertCaoCaoCanTake(game, events, B, BS8008.getCardId());
    }

    @Test
    @DisplayName("南蠻入侵途中有反賊死亡、獎勵摸牌時牌堆用完：之後曹操仍可以拿走南蠻入侵")
    void barbarianInvasionDuringRewardDraw() {
        Game game = createGame(General.甘寧, General.張飛, General.曹操, General.孫權);
        Role[] roles = {Role.TRAITOR, Role.REBEL, Role.MONARCH, Role.REBEL};
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
        hand(game, A, new BarbarianInvasion(SS7007));
        game.getPlayer(B).damage(3);
        game.setDeck(new Deck(new ArrayList<>()));
        game.getGraveyard().add(new ArrayList<>(List.of(new Peach(BH3029), new Peach(BH4030), new Dodge(BH2028), new Dodge(BHK039))));
        game.playerPlayCard(A, SS7007.getCardId(), "", PlayType.ACTIVE.getPlayType());
        skip(game, B, A);
        while (!game.getPlayer(B).isAlreadyDeath()) {
            skip(game, game.getActivePlayer().getId(), B);
        }
        assertEquals(3, game.getPlayer(A).getHandSize(), "擊殺反賊的獎勵");
        assertEquals(C, game.getActivePlayer().getId());

        assertCaoCaoCanTake(game, skip(game, C, A), C, SS7007.getCardId());
    }

    @Test
    @DisplayName("結算中的牌以外已經不夠摸：全部洗回，牌局不能中斷")
    void fallsBackWhenNotEnoughCards() {
        Game game = createGame(General.馬超, General.關羽, General.張飛, General.甘寧);
        hand(game, A, new Kill(BS8008));
        game.setDeck(new Deck(new ArrayList<>()));
        assertDoesNotThrow(() -> game.playerPlayCard(A, BS8008.getCardId(), B, PlayType.ACTIVE.getPlayType()));
    }
}
