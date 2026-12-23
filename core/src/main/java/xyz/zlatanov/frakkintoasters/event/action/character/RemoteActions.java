package xyz.zlatanov.frakkintoasters.event.action.character;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.RebelBasestarCost;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.REBEL_BASESTAR;

/**
 * The location actions an ability lets a player take from wherever he is: Louis Hoshi's "Organized" and Sharon
 * "Athena" Agathon's "Resolute". The turn allows that one location ({@code TurnView.remoteActionLocation}), the
 * location's own decision asks for the action, and {@link EndRemoteActionEvent} ends it.
 */
@NoArgsConstructor(access = PRIVATE)
public final class RemoteActions {

    /**
     * @param spentTokens the miracle tokens the ability is yet to spend, when it is asked before them: a Rebel Basestar
     *                    location costs a token or a Super Crisis Card on top
     * @return the locations whose action the player could take there now: undamaged, with something for the action to
     * do. A human may take the check of the "Brig" or "Detention" from outside: "If the check is passed, Hoshi moves to any
     * location on Galactica (NC for Detention)" (Tim Uren in the BoardGameGeek FAQ). While Galactica is away only New Caprica's
     * locations have one, whose Cylon Actions go with the Cylon locations (FAQ)
     */
    public static List<Location> locations(GameView game, PlayerView player, boolean withCylonLocations, int spentTokens) {
        return Arrays.stream(Location.values())
                .filter(location -> !location.isSpaceLocation())
                .filter(location -> player.isHuman() || location != BRIG && location != DETENTION)
                .filter(location -> withCylonLocations || !location.isCylonLocation())
                .filter(location -> LocationEvent.canAct(game, player, location, withCylonLocations))
                .filter(location -> location.area() != REBEL_BASESTAR
                        || RebelBasestarCost.canPayAfterSpending(player, spentTokens))
                .toList();
    }

    /**
     * @return whether he takes the check of the "Brig" or "Detention" from outside, so a pass moves him from where he is
     */
    public static boolean actsAt(GameView game, int playerNumber, Location location) {
        return game.turn().remoteActionLocation(playerNumber).equals(Optional.of(location));
    }

    public static Followup actAt(GameOps ops, int playerNumber, Location location) {
        ops.allowRemoteAction(playerNumber, location);
        return all(new PlayerDecisionEvent<>(playerNumber, LocationEvent.class), new EndRemoteActionEvent(playerNumber));
    }
}
