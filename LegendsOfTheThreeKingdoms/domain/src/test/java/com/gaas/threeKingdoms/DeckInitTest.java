package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class DeckInitTest {

    @Test
    public void everyPlayCardHasFactoryEntry() {
        List<String> missing = Arrays.stream(PlayCard.values())
                .filter(pc -> PlayCard.findById(pc.getCardId()) == null)
                .map(PlayCard::getCardId)
                .collect(Collectors.toList());
        assertTrue(missing.isEmpty(), "以下 PlayCard 沒有 factory：" + missing);
    }

    @Test
    public void standardDeckHas104CardsWithCorrectComposition() {
        Deck deck = new Deck();
        deck.init();
        List<HandCard> cards = deck.getCardDeck();

        assertEquals(104, cards.size());
        assertEquals(104, cards.stream().map(HandCard::getId).distinct().count(), "牌 id 不可重複");

        Map<String, Long> counts = cards.stream()
                .filter(c -> !(c instanceof EquipmentCard))
                .collect(Collectors.groupingBy(HandCard::getName, Collectors.counting()));

        Map<String, Long> expected = new LinkedHashMap<>();
        expected.put("殺", 30L);
        expected.put("閃", 15L);
        expected.put("桃", 8L);
        expected.put("決鬥", 3L);
        expected.put("過河拆橋", 6L);
        expected.put("順手牽羊", 5L);
        expected.put("無中生有", 4L);
        expected.put("借刀殺人", 2L);
        expected.put("無懈可擊", 3L);
        expected.put("南蠻入侵", 3L);
        expected.put("萬箭齊發", 1L);
        expected.put("桃園結義", 1L);
        expected.put("五穀豐登", 2L);
        expected.put("樂不思蜀", 3L);
        expected.put("閃電", 1L);
        assertEquals(expected, counts, "非裝備牌組成不符標準版");

        long equipment = cards.stream().filter(c -> c instanceof EquipmentCard).count();
        assertEquals(17, equipment, "裝備牌應為 17 張");
    }

    @Test
    public void diamondQueenPeachIsInDeck() {
        Deck deck = new Deck();
        deck.init();
        assertTrue(deck.getCardDeck().stream().anyMatch(c -> "BDQ090".equals(c.getId())));
    }
}
