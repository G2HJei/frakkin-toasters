package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public final class CrossroadsSides {

    private CrossroadsSides() {
    }

    /**
     * A player's side in the Crossroads phase (rule 15.3): a Cylon Leader's by his Infiltration as the phase began
     * (rule 15.3.2), anyone else's by {@code isHuman()}, so an unrevealed Cylon is a human (rule 15.3.1).
     */
    public static boolean onHumanSide(GameView game, PlayerView player) {
        val crossroads = game.crossroads();
        if (crossroads != null && crossroads.step() != CrossroadsStep.OVER) {
            if (crossroads.humanLeaders().contains(player.number())) {
                return true;
            }
            if (crossroads.cylonLeaders().contains(player.number())) {
                return false;
            }
        }
        return player.isHuman();
    }

    // The Cylon players with a character, clockwise from the given player.
    static List<PlayerView> cylonsFrom(GameView game, int playerNumber) {
        return playersFrom(game, playerNumber).stream()
                .filter(player -> player.character() != null && !onHumanSide(game, player))
                .toList();
    }
}
