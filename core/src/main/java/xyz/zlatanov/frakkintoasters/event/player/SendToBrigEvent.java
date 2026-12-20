package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.board.Location;

/**
 * Who decides is up to the wrapping PlayerDecisionEvent.
 *
 * @param location the "Brig" or "Detention" where the effect says which, whatever the character's board: a Quorum Card's
 *                 (rule 9.8.2.1). {@code null} for the one of the board he is on (rule 9.8.2).
 */
public record SendToBrigEvent(int targetPlayerNumber, Location location) implements Event {

    public SendToBrigEvent(int targetPlayerNumber) {
        this(targetPlayerNumber, null);
    }
}
