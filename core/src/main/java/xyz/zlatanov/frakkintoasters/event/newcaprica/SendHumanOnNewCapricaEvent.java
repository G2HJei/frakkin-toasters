package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// A New Caprica Crisis Card's player picks a human player on New Caprica to send to "Detention" or to the "Medical
// Center", e.g. "Demanded Surrender"'s President. The answer to an offer of every human there who can go.
public record SendHumanOnNewCapricaEvent(int playerNumber, int targetPlayerNumber, Location location)
        implements PlayerEvent {
}
