package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.scrollcard.BarbarianInvasion;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 南蠻入侵問到主公劉備、改由蜀將以激將代出時：當前回應者（activePlayer）是被問的蜀將，不是劉備。 */
public class JiJiangBarbarianActivePlayerTest extends PassiveSkillTestBase {

    private static final String A = "player-a", B = "player-b", C = "player-c", D = "player-d";

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    /** a 甘寧出南蠻；c 是主公劉備，d 趙雲（蜀）可以代出。 */
    private Game barbarianInvasion(General b) {
        Game game = createGame(General.甘寧, b, General.劉備, General.趙雲);
        Role[] roles = {Role.REBEL, Role.TRAITOR, Role.MONARCH, Role.MINISTER};
        for (int i = 0; i < roles.length; i++) {
            game.getPlayers().get(i).setRoleCard(new RoleCard(roles[i]));
        }
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(new BarbarianInvasion(SS7007), new Peach(BH3029))));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS8008), new Peach(BH4030))));
        game.getPlayer(D).getHand().addCardToHand(new ArrayList<>(List.of(new Kill(BS9009))));
        return game;
    }

    private static void assertZhaoYunIsAsked(Game game, List<DomainEvent> events) {
        assertTrue(events.stream().anyMatch(e -> e instanceof AskSkillEffectEvent ask
                && "激將".equals(ask.getSkillName()) && D.equals(ask.getPlayerId())));
        assertEquals(D, game.getActivePlayer().getId());
        List<String> broadcast = events.stream().filter(e -> e instanceof GameStatusEvent)
                .map(e -> ((GameStatusEvent) e).getRound().getActivePlayer()).toList();
        assertEquals(List.of(D), broadcast, "推播給前端的當前回應者也要是趙雲");
    }

    private static void zhaoYunSuppliesKill(Game game) {
        game.playerUseSkillEffect(D, "激將", "ACCEPT", List.of(BS9009.getCardId()), null);
        assertEquals(D, game.getActivePlayer().getId(), "劉備已由趙雲代出，接著問趙雲自己");
        game.playerPlayCard(D, "", "", PlayType.SKIP.getPlayType());
        assertEquals(4, game.getPlayer(C).getHP());
        assertEquals(3, game.getPlayer(D).getHP());
        assertTrue(game.isTopBehaviorEmpty());
        assertEquals(A, game.getActivePlayer().getId());
    }

    @Test
    @DisplayName("前一位不出殺（扣血）→ 輪到劉備 → 問趙雲")
    void afterDamage() {
        Game game = barbarianInvasion(General.關羽);
        game.playerPlayCard(A, SS7007.getCardId(), "", PlayType.ACTIVE.getPlayType());
        assertZhaoYunIsAsked(game, game.playerPlayCard(B, "", "", PlayType.SKIP.getPlayType()));
        zhaoYunSuppliesKill(game);
    }

    @Test
    @DisplayName("前一位出殺 → 輪到劉備 → 問趙雲")
    void afterKill() {
        Game game = barbarianInvasion(General.關羽);
        game.playerPlayCard(A, SS7007.getCardId(), "", PlayType.ACTIVE.getPlayType());
        assertZhaoYunIsAsked(game, game.playerPlayCard(B, BS8008.getCardId(), "", PlayType.INACTIVE.getPlayType()));
        zhaoYunSuppliesKill(game);
    }

    @Test
    @DisplayName("先問無懈可擊、都不出 → 問趙雲")
    void afterWardSkipped() {
        Game game = barbarianInvasion(General.關羽);
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Ward(SSJ011))));
        game.playerPlayCard(A, SS7007.getCardId(), "", PlayType.ACTIVE.getPlayType());
        game.playWardCard(B, "", PlayType.SKIP.getPlayType()); // 整張
        game.playWardCard(B, "", PlayType.SKIP.getPlayType()); // 對 B
        game.playerPlayCard(B, "", "", PlayType.SKIP.getPlayType());
        List<DomainEvent> events = game.playWardCard(B, "", PlayType.SKIP.getPlayType()); // 對劉備
        assertZhaoYunIsAsked(game, events);
    }
}
