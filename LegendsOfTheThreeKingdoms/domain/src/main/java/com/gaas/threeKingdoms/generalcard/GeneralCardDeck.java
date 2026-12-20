package com.gaas.threeKingdoms.generalcard;

import lombok.Data;
import com.gaas.threeKingdoms.utils.ShuffleWrapper;

import java.util.*;

@Data
public class GeneralCardDeck {

    private static final int FIXED_CARD_NUMBER = 5;
    /** 非主公玩家每人可選武將數（標準）。 */
    public static final int OTHERS_OFFER_SIZE = 3;
    /** 將池不夠時的下限：每人至少 2 張。 */
    public static final int OTHERS_MIN_OFFER_SIZE = 2;

    private Stack<GeneralCard> generalStack = new Stack<>();

    /** 發給主公的候選武將（主公選完前保留，選完後把沒選的放回將池）。 */
    private List<GeneralCard> monarchCandidates = new ArrayList<>();

    public void initGeneralCardDeck() {
        General[] generalNames = General.values();
        for (int i = generalNames.length - 1; i >= 3; i--) {
            GeneralCard generalCard = new GeneralCard(generalNames[i]);
            generalStack.add(generalCard);
            GeneralCard.generals.put(generalNames[i].getGeneralId(), generalCard);
        }
        ShuffleWrapper.shuffle(generalStack);
        //讓劉備,曹操,孫權在最上面
        for (int i = 0; i < 3; i++) {
            GeneralCard generalCard = new GeneralCard(generalNames[i]);
            generalStack.add(generalCard);
            GeneralCard.generals.put(generalNames[i].getGeneralId(), generalCard);
        }
    }

    public List<GeneralCard> drawGeneralCards(int needCardCount) {
        if (isNotValid()) {
            return null;
        }
        List<GeneralCard> cards = new ArrayList<>();
        for (int i = 0; i < needCardCount; i++) {
            cards.add(generalStack.pop());
        }

        return cards;
    }

    /** 抽主公候選武將並記錄下來，主公選完後才能把沒選的放回將池。 */
    public List<GeneralCard> drawMonarchCandidates(int needCardCount) {
        List<GeneralCard> cards = drawGeneralCards(needCardCount);
        monarchCandidates = cards == null ? new ArrayList<>() : new ArrayList<>(cards);
        return cards;
    }

    /**
     * 主公沒選的候選武將放回將池底部（不打亂既有牌序，牌堆頂的發牌結果不變）。
     */
    public void returnUnchosenMonarchCandidates(String chosenGeneralId) {
        if (monarchCandidates == null) {
            monarchCandidates = new ArrayList<>();
            return;
        }
        for (GeneralCard candidate : monarchCandidates) {
            if (!candidate.getGeneralId().equals(chosenGeneralId)) {
                generalStack.add(0, candidate);
            }
        }
        monarchCandidates = new ArrayList<>();
    }

    /**
     * 非主公每人可選幾張：標準 3 張；將池不夠每人 3 張時改為每人 2 張；連 2 張都不夠則拒絕。
     */
    public int offerSizeForOthers(int otherPlayerCount) {
        if (otherPlayerCount <= 0) {
            return OTHERS_OFFER_SIZE;
        }
        int available = generalStack.size();
        if (available >= otherPlayerCount * OTHERS_OFFER_SIZE) {
            return OTHERS_OFFER_SIZE;
        }
        if (available >= otherPlayerCount * OTHERS_MIN_OFFER_SIZE) {
            return OTHERS_MIN_OFFER_SIZE;
        }
        throw new IllegalStateException(String.format(
                "將池只剩 %d 張，不足以讓 %d 位玩家每人至少選 %d 張武將", available, otherPlayerCount, OTHERS_MIN_OFFER_SIZE));
    }

    private boolean isNotValid() {
        return generalStack.isEmpty();
    }

}
