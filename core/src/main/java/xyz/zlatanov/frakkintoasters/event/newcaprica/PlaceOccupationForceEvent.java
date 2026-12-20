package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// An occupation force from the supply on a location of its track, none once all 4 are on the board (rule 8.6.1.2).
public record PlaceOccupationForceEvent(Location location) implements Event {
}
