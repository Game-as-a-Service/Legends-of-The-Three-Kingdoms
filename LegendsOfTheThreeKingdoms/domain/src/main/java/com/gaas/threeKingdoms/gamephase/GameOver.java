package com.gaas.threeKingdoms.gamephase;

import com.gaas.threeKingdoms.Game;

/**
 * 勝負已分。勝利者由 DyingAskPeachBehavior 依死者身分與存活陣營判定後放進 GameOverEvent；
 * 這個 phase 只用來擋掉後續操作（Game#isGameOver）。
 */
public class GameOver extends GamePhase {

    public GameOver(Game game) {
        super(game);
        this.phaseName  = "GameOver";
    }
}
