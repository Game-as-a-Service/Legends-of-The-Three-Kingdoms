package com.gaas.threeKingdoms.handcard;

import com.gaas.threeKingdoms.utils.ShuffleWrapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Stack;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Deck {
    private Stack<HandCard> cardDeck = new Stack<>();

    public void init() {
        Arrays.stream(PlayCard.values())
                .map(playCard -> Objects.requireNonNull(
                        PlayCard.findById(playCard.getCardId()),
                        () -> "PlayCard " + playCard.getCardId() + " 沒有在 CARD_FACTORY_MAP 註冊，牌堆會少牌"))
                .forEach(cardDeck::add);
        shuffle();
    }



    public Deck(List<HandCard> handCards) {
        cardDeck.addAll(handCards);
    }

    public void shuffle() {
        ShuffleWrapper.shuffle(cardDeck);
    }

    public List<HandCard> deal(int number) {
        return Stream.generate(cardDeck::pop)
                .limit(number)
                .collect(Collectors.toList());
    }

    public boolean isDeckLessThanCardNum(int requiredCardNum) {
        return cardDeck.size() < requiredCardNum;
    }

    public void add(List<HandCard> handCards) {
        cardDeck.addAll(handCards);
    }

    /** 把牌接在剩餘牌堆之下（棄牌堆洗回時用）。 */
    public void addToBottom(List<HandCard> handCards) {
        cardDeck.addAll(0, handCards);
    }

    public int size() {
        return cardDeck.size();
    }

    /** 觀星：把牌放回牌堆頂（list 第一張 = 下一張被抽的牌）。 */
    public void putBackOnTop(List<HandCard> cards) {
        for (int i = cards.size() - 1; i >= 0; i--) {
            cardDeck.push(cards.get(i));
        }
    }

    /** 不移除地查看牌堆頂 n 張（list 第一張 = 下一張被抽的牌）；不足 n 張時回傳全部。 */
    public List<HandCard> peekTop(int number) {
        int n = Math.min(number, cardDeck.size());
        List<HandCard> top = new java.util.ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            top.add(cardDeck.get(cardDeck.size() - 1 - i));
        }
        return top;
    }

    /** 觀星：把牌放到牌堆底。 */
    public void putAtBottom(List<HandCard> cards) {
        for (HandCard card : cards) {
            cardDeck.insertElementAt(card, 0);
        }
    }
}
