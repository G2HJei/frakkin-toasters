package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// After the die roll of an attack on the occupation forces in the location. He may have left it since, e.g. for
// "Detention" by the Mutiny Card that his discard for "Hotshot" drew.
public record AttackOccupationForcesResultEvent(int playerNumber, Location location) implements PlayerEvent {
}
