package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.SHIPYARD;

// Shipyard (New Caprica location)
// Cylon Action: Look at the top Locked civilian ship, then place it on the top or the bottom of the stack.
public record ShipyardCylonEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return SHIPYARD;
    }
}
