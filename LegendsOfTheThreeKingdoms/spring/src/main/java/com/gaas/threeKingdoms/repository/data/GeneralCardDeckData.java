package com.gaas.threeKingdoms.repository.data;


import com.gaas.threeKingdoms.generalcard.General;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.generalcard.GeneralCardDeck;
import com.gaas.threeKingdoms.handcard.Deck;
import com.gaas.threeKingdoms.handcard.HandCard;
import com.gaas.threeKingdoms.handcard.PlayCard;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeneralCardDeckData {

    private List<String> generalStack = new ArrayList<>();

    /** 主公候選武將（主公選將前保留，選完後沒選的會放回將池）；舊資料為 null。 */
    private List<String> monarchCandidates = new ArrayList<>();

    public GeneralCardDeckData(List<String> generalStack) {
        this.generalStack = generalStack;
        this.monarchCandidates = new ArrayList<>();
    }

    public GeneralCardDeck toDomain() {
        GeneralCardDeck deck = new GeneralCardDeck();
        for (String generalId : this.generalStack) {
            deck.getGeneralStack().push(new GeneralCard(General.findById(generalId)));
        }
        List<GeneralCard> candidates = new ArrayList<>();
        if (this.monarchCandidates != null) {
            for (String generalId : this.monarchCandidates) {
                candidates.add(new GeneralCard(General.findById(generalId)));
            }
        }
        deck.setMonarchCandidates(candidates);
        return deck;
    }

    public static GeneralCardDeckData fromDomain(GeneralCardDeck deck) {
        GeneralCardDeckData deckData = new GeneralCardDeckData();
        List<String> cardIds = new ArrayList<>();
        for (GeneralCard generalCard : deck.getGeneralStack()) {
            cardIds.add(generalCard.getGeneralId());
        }
        deckData.setGeneralStack(cardIds);
        List<String> candidateIds = new ArrayList<>();
        if (deck.getMonarchCandidates() != null) {
            for (GeneralCard generalCard : deck.getMonarchCandidates()) {
                candidateIds.add(generalCard.getGeneralId());
            }
        }
        deckData.setMonarchCandidates(candidateIds);
        return deckData;
    }
}
