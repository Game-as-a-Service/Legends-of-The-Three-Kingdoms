package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.PeachEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.PlayType;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.Peach;
import com.gaas.threeKingdoms.player.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 使用者回報：孫尚香出桃救主公孫權，因救援多回 1 點，但右側紀錄沒有說明這是技能效果。
 */
public class JiuYuanMessageTest extends PassiveSkillTestBase {

    /** a（主公孫權）受致命傷後，由 giverId 出桃；前面被問到的人都放棄。 */
    private List<DomainEvent> peachForDyingSunQuan(Game game, String giverId) {
        Player a = game.getPlayer("player-a");
        a.getBloodCard().setHp(1);
        Kill kill = new Kill(BS8008);
        game.getGraveyard().add(kill);
        game.getDamagedEvent("player-a", "player-c", kill.getId(), kill, "inactive",
                1, a, game.getCurrentRound(), Optional.empty());
        for (String playerId : List.of("player-a", "player-b", "player-c", "player-d")) {
            if (playerId.equals(giverId)) {
                break;
            }
            game.playerPlayCard(playerId, "", "player-a", PlayType.SKIP.getPlayType());
        }
        game.getPlayer(giverId).getHand().addCardToHand(new Peach(BH3029));
        return game.playerPlayCard(giverId, BH3029.getCardId(), "player-a", PlayType.ACTIVE.getPlayType());
    }

    private List<SkillEffectEvent> jiuYuanEvents(List<DomainEvent> events) {
        return events.stream()
                .filter(e -> e instanceof SkillEffectEvent s && "救援".equals(s.getSkillName()))
                .map(e -> (SkillEffectEvent) e).toList();
    }

    @DisplayName("吳將（孫尚香）出桃救主公孫權 → 回 2 點，出桃後有救援的說明")
    @Test
    public void wuPeach_emitsJiuYuanMessageAfterPeach() {
        Game game = createGame(General.孫權, General.孫尚香, General.甘寧, General.甘寧);

        List<DomainEvent> events = peachForDyingSunQuan(game, "player-b");

        assertEquals(2, game.getPlayer("player-a").getHP());
        List<SkillEffectEvent> jiuYuan = jiuYuanEvents(events);
        assertEquals(1, jiuYuan.size(), "救援只說明一次");
        SkillEffectEvent event = jiuYuan.get(0);
        assertEquals("孫權 發動救援：桃多回復 1 點體力", event.getMessage());
        assertEquals("player-a", event.getPlayerId(), "救援是孫權的技能");
        assertEquals("player-b", event.getDataPlayerId(), "出桃的人");
        assertEquals(List.of(BH3029.getCardId()), event.getDataCardIds());
        assertTrue(event.isAccepted());

        int peachIndex = events.indexOf(events.stream().filter(e -> e instanceof PeachEvent).findFirst().orElseThrow());
        assertEquals(peachIndex + 1, events.indexOf(event), "說明緊接在出桃回血之後");
    }

    @DisplayName("非吳將（劉備）出桃、孫權自己出桃 → 只回 1 點，沒有救援的說明")
    @Test
    public void noBonus_noJiuYuanMessage() {
        Game nonWu = createGame(General.孫權, General.劉備, General.甘寧, General.甘寧);
        assertTrue(jiuYuanEvents(peachForDyingSunQuan(nonWu, "player-b")).isEmpty());
        assertEquals(1, nonWu.getPlayer("player-a").getHP());

        Game self = createGame(General.孫權, General.孫尚香, General.甘寧, General.甘寧);
        assertTrue(jiuYuanEvents(peachForDyingSunQuan(self, "player-a")).isEmpty());
        assertEquals(1, self.getPlayer("player-a").getHP());
    }
}
