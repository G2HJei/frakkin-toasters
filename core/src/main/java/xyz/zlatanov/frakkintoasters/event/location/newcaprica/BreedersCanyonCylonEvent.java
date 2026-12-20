package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.BREEDERS_CANYON;

// Breeder's Canyon (New Caprica location)
// Cylon Action: Draw the top Crisis Card and resolve it. There is no Prepare for Jump step this turn.
public record BreedersCanyonCylonEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return BREEDERS_CANYON;
    }
}
