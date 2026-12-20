package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// A card destroys an occupation force: the player it names picks the location, where tokens stand in several.
public record DestroyOccupationForceEvent(int playerNumber, Location location) implements PlayerEvent {
}
