package com.gaas.threeKingdoms.data;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.AskStonePiercingAxeEffectEvent;
import com.gaas.threeKingdoms.gamephase.Normal;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.StonePiercingAxeCard;
import com.gaas.threeKingdoms.player.*;
import com.gaas.threeKingdoms.repository.data.GameData;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.RoundPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/** 每個請求之間都經過存檔／讀檔，貫石斧強制命中要和沒存檔時一樣造成傷害。 */
public class StonePiercingAxeConvertedKillReloadTest {

    private static final String A = "player-a", B = "player-b";

    private static Player player(String id, General general, Role role) {
        return new Player(new Hand(), id, new RoleCard(role), new GeneralCard(general), new BloodCard(4), HealthStatus.ALIVE, new Equipment());
    }

    private static Game reload(Game game) {
        return GameData.fromDomain(game).toDomain();
    }

    private static Game gameWithAxe(General attacker, General target) {
        Game game = new Game();
        game.initDeck();
        game.setGameId("my-id");
        game.setPlayers(Arrays.asList(player(A, attacker, Role.MONARCH), player(B, target, Role.REBEL),
                player("player-c", General.張飛, Role.MINISTER), player("player-d", General.甘寧, Role.TRAITOR)));
        game.setCurrentRound(new Round(game.getPlayer(A)));
        game.getCurrentRound().setRoundPhase(RoundPhase.Action);
        game.enterPhase(new Normal(game));
        game.getPlayer(A).getEquipment().setWeapon(new StonePiercingAxeCard(ED5083));
        game.getPlayer(B).getHand().addCardToHand(new ArrayList<>(List.of(new Dodge(BHK039), new Peach(BH3029))));
        return game;
    }

    private static Game forceHit(Game game, String skillName, PlayCard source) {
        game.getPlayer(A).getHand().addCardToHand(new ArrayList<>(List.of(PlayCard.findById(source.getCardId()), new Kill(BS8008), new Kill(BS9009))));
        game = reload(game);
        game.playerUseSkillEffect(A, skillName, "KILL", List.of(source.getCardId()), B);
        game = reload(game);
        game.playerPlayCard(B, BHK039.getCardId(), "", PlayType.INACTIVE.getPlayType());
        game = reload(game);
        game.playerUseStonePiercingAxeEffect(A, AskStonePiercingAxeEffectEvent.Choice.DISCARD_TWO,
                List.of(BS8008.getCardId(), BS9009.getCardId()));
        return reload(game);
    }

    @Test
    @DisplayName("趙雲用龍膽把閃當殺，對方出閃後貫石斧強制命中 → 扣 1 點體力")
    public void longDan() {
        Game game = forceHit(gameWithAxe(General.趙雲, General.關羽), "龍膽", BH2028);

        assertEquals(3, game.getPlayer(B).getHP());
        assertTrue(game.isTopBehaviorEmpty());
        assertEquals(A, game.getActivePlayer().getId());
    }

    @Test
    @DisplayName("關羽用武聖把桃當殺，對方出閃後貫石斧強制命中 → 扣 1 點體力，不是變成吃桃")
    public void wuSheng() {
        Game game = gameWithAxe(General.關羽, General.趙雲);
        game.getPlayer(B).damage(1);

        assertEquals(2, forceHit(game, "武聖", BH4030).getPlayer(B).getHP());
    }

    @Test
    @DisplayName("曹操被轉化殺強制命中後，奸雄可以拿到那張來源牌")
    public void jianXiongTakesSourceCard() {
        Game game = forceHit(gameWithAxe(General.趙雲, General.曹操), "龍膽", BH2028);

        game.playerUseJianXiongEffect(B, com.gaas.threeKingdoms.events.AskJianXiongEffectEvent.Choice.ACCEPT);
        assertEquals(3, game.getPlayer(B).getHP());
        assertTrue(game.getPlayer(B).getHand().getCard(BH2028.getCardId()).isPresent());
    }
}
