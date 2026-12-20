package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.officials.BrigTitles;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;

public class MoveFromBrigEventProcessor extends EventProcessor<MoveFromBrigEvent> {

    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && game.imprisoned(game.player(event.targetPlayerNumber()))
                && isOnItsBoard(game.locate(game.player(event.targetPlayerNumber()).character()).orElseThrow(), event.destination());
    }

    // A location of the prison's own board that isn't hazardous, e.g. for a "Presidential Pardon": on Galactica from the
    // "Brig", on New Caprica from "Detention" (rule 9.8.2).
    public static boolean isValidDestination(Location prison, Location destination) {
        return isOnItsBoard(prison, destination) && !destination.isHazardousLocation();
    }

    // Any other location of the prison's board, hazardous ones included, e.g. for "Make a Deal". The card that moves the
    // character checks its own limits.
    public static boolean isOnItsBoard(Location prison, Location destination) {
        return destination != null && destination != prison
                && LocationsArea.of(prison).locations().contains(destination);
    }

    @Override
    public Followup process() {
        ops.player(event.targetPlayerNumber()).moveTo(event.destination());
        return BrigTitles.afterLeaving(game);
    }
}
