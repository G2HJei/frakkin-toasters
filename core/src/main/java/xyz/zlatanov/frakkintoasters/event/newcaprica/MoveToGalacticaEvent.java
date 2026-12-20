package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// The "Shipyard", after an evacuation: he may move to any Galactica location, without a discard.
@Source(location = Location.SHIPYARD)
public record MoveToGalacticaEvent(int playerNumber, Location destination) implements PlayerEvent {
}
