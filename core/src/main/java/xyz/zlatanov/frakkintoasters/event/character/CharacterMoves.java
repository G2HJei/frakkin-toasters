package xyz.zlatanov.frakkintoasters.event.character;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Optional;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESURRECTION_SHIP;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.NEW_CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.REBEL_BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.CLOUDED;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HERETIC;

@NoArgsConstructor(access = PRIVATE)
public final class CharacterMoves {

    /**
     * Leoben Conoy's "Clouded": no move of his own choosing ends where another character stands. A card or another
     * player may still put him there.
     */
    public static boolean cloudedBlocks(GameView game, PlayerView player, Location destination) {
        return player.hasAbility(CLOUDED) && game.players().stream()
                .filter(other -> other.number() != player.number() && other.character() != null)
                .anyMatch(other -> game.locate(other.character()).equals(Optional.of(destination)));
    }

    /**
     * Who may move to a location (rules 8.3.1, 9.10.1, 9.8, 14.4.3, 14.5.3): one in play, a Cylon location for a Cylon
     * player only, a location of the Rebel Basestar for the side its allegiance marker shows, a New Caprica location for
     * either side, and any other location for a human. While Galactica is away, only New Caprica's. An Infiltrating
     * Cylon Leader counts as human, one who isn't as a Cylon ({@code isHuman()}).
     */
    public static boolean mayEnter(GameView game, PlayerView player, Location location) {
        if (!game.inPlay(location)) {
            return false;
        }
        if (location.area() == NEW_CAPRICA) {
            return true;
        }
        if (game.galacticaAway()) {
            return false;
        }
        if (location.area() == REBEL_BASESTAR) {
            return onTheBasestarsSide(game, player);
        }
        return player.isHuman() != location.isCylonLocation();
    }

    // The side of the Rebel Basestar's allegiance marker: only they activate its locations (rule 9.10.1).
    public static boolean onTheBasestarsSide(GameView game, PlayerView player) {
        return game.boards().rebelBasestar().allegiance() == (player.isHuman() ? Allegiance.HUMAN : Allegiance.CYLON);
    }

    /**
     * D'Anna Biers' "Heretic": she leaves the "Resurrection Ship" only by discarding a Super Crisis Card. The sheet names
     * the "Resurrection Ship" itself, so "Hub Destroyed" costs her nothing.
     */
    public static boolean hereticCost(GameView game, PlayerView player) {
        return player.hasAbility(HERETIC) && game.locate(player.character()).equals(Optional.of(RESURRECTION_SHIP));
    }

    public static boolean hereticHeld(GameView game, PlayerView player) {
        return hereticCost(game, player) && player.superCrisisCards().isEmpty();
    }
}
