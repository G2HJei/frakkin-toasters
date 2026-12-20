package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.BREEDERS_CANYON;

// Breeder's Canyon (New Caprica location)
// Human Action: Lose 1 of your highest resource to advance the fleet marker 1 space on the Jump Preparation track.
public record BreedersCanyonEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return BREEDERS_CANYON;
    }
}
