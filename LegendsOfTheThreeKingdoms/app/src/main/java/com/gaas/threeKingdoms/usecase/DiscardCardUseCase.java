package com.gaas.threeKingdoms.usecase;

import com.gaas.threeKingdoms.Game;
import com.gaas.threeKingdoms.events.DomainEvent;
import com.gaas.threeKingdoms.exception.NotFoundException;
import com.gaas.threeKingdoms.outport.GameRepository;
import jakarta.inject.Named;
import lombok.RequiredArgsConstructor;

import java.util.List;

@RequiredArgsConstructor
@Named
public class DiscardCardUseCase {

    private final GameRepository repository;

    /**
     * @param playerId 棄牌玩家 ID；可為 null（舊前端只送 cardIds 陣列），此時略過回合玩家身分檢查
     */
    public void execute(String gameId, String playerId, List<String> cardIds, DiscardPresenter presenter) {
        Game game = repository.findById(gameId)
                .orElseThrow(() -> new NotFoundException("Game not found"));
        List<DomainEvent> events = game.playerDiscardCard(playerId, cardIds);
        repository.save(game);
        presenter.renderEvents(events);
    }

    public interface DiscardPresenter<T> {
        void renderEvents(List<DomainEvent> events);

        T present();
    }
}
