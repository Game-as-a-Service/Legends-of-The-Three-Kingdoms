package com.gaas.threeKingdoms.skill;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.events.DrawCardEvent;
import com.gaas.threeKingdoms.events.SkillEffectEvent;
import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.handcard.basiccard.Dodge;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.scrollcard.Dismantle;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.gaas.threeKingdoms.handcard.PlayCard.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 自動摸牌的技能（集智、連營）要先發一則 SkillEffectEvent 讓前端戰報看得到是哪個技能，再接摸牌事件。
 * 原本只發 DrawCardEvent（訊息「玩家摸牌」），看不出黃月英／陸遜發動了技能。
 */
public class AutoDrawSkillAnnouncementTest extends PassiveSkillTestBase {

    @Override
    protected boolean startInActionPhase() {
        return true;
    }

    private static int indexOfSkill(List<DomainEvent> events, String skillName) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i) instanceof SkillEffectEvent se && skillName.equals(se.getSkillName())) return i;
        }
        return -1;
    }

    private static int indexOfDraw(List<DomainEvent> events, int from) {
        for (int i = from; i < events.size(); i++) {
            if (events.get(i) instanceof DrawCardEvent) return i;
        }
        return -1;
    }

    @DisplayName("黃月英使用過河拆橋 → 先發「黃月英 發動集智，摸 1 張牌」，接著摸牌事件")
    @Test
    public void jiZhiAnnouncesBeforeDraw() {
        Game game = createGame(General.黃月英, General.劉備, General.孫權, General.孫權);
        game.getPlayer("player-a").getHand().addCardToHand(new Dismantle(SS3003));
        game.getPlayer("player-b").getHand().addCardToHand(new Kill(BS9009));

        List<DomainEvent> events = game.playerPlayCard("player-a", SS3003.getCardId(), "player-b", "active");

        int skill = indexOfSkill(events, "集智");
        assertTrue(skill >= 0, "要有集智的 SkillEffectEvent：" + events);
        SkillEffectEvent se = (SkillEffectEvent) events.get(skill);
        assertEquals("黃月英 發動集智，摸 1 張牌", se.getMessage());
        assertEquals("player-a", se.getPlayerId());
        assertTrue(indexOfDraw(events, skill + 1) > skill, "集智訊息之後接摸牌事件");
    }

    @DisplayName("陸遜出閃用掉最後一張手牌 → 先發「陸遜 發動連營，摸 1 張牌」，接著摸牌事件")
    @Test
    public void lianYingAnnouncesBeforeDraw() {
        Game game = createGame(General.甘寧, General.陸遜, General.甘寧, General.甘寧);
        game.getPlayer("player-a").getHand().addCardToHand(new Kill(BS8008));
        game.getPlayer("player-b").getHand().addCardToHand(new Dodge(BH2028));
        game.playerPlayCard("player-a", BS8008.getCardId(), "player-b", "active");

        List<DomainEvent> events = game.playerPlayCard("player-b", BH2028.getCardId(), "player-a", "active");

        int skill = indexOfSkill(events, "連營");
        assertTrue(skill >= 0, "要有連營的 SkillEffectEvent：" + events);
        assertEquals("陸遜 發動連營，摸 1 張牌", events.get(skill).getMessage());
        assertTrue(indexOfDraw(events, skill + 1) > skill, "連營訊息之後接摸牌事件");
        assertEquals(1, game.getPlayer("player-b").getHandSize());
    }
}
