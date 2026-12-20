package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.player.Player;
import lombok.Builder;

import java.util.ArrayList;
import java.util.List;

public class SeatingChart {

    private ArrayList<Player> players;

    public SeatingChart(ArrayList<Player> players) {
        this.players = players;
    }

    public List<Player> getPlayers() {
        return players;
    }

    /** 是否仍在座位表上（存活）。陣亡玩家會被 Game.removeDyingPlayer 移出座位表。 */
    public boolean isSeated(Player player) {
        return players.contains(player);
    }

    // Calculate the distance between two players
    // 任一方不在座位表上（已陣亡）時直接報錯：indexOf = -1 會算出 1 之類的小距離，讓死人被殺／順手牽羊指定
    public int calculateDistance(Player player, Player targetPlayer) {
        int seat1 = players.indexOf(player);
        int seat2 = players.indexOf(targetPlayer);
        if (seat1 < 0 || seat2 < 0) {
            throw new IllegalArgumentException(String.format("Cannot calculate distance: %s is not seated (already dead)",
                    seat1 < 0 ? player.getId() : targetPlayer.getId()));
        }

        int totalSeats = players.size();
        int distanceClockwise = (seat2 - seat1 + totalSeats) % totalSeats;
        int distanceCounterClockwise = (seat1 - seat2 + totalSeats) % totalSeats;
        // Return the shorter distance of clockwise and counterclockwise
        return Math.min(distanceClockwise, distanceCounterClockwise);
    }

    public Player getNextPlayer(Player player) {
        int seat = (players.indexOf(player) + 1) % players.size();
        return players.get(seat);
    }

    public Player getPrePlayer(Player player) {
        int seat = (players.indexOf(player) - 1 + players.size()) % players.size();
        return players.get(seat);
    }
}
