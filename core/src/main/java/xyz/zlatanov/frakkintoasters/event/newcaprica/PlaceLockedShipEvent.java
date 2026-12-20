package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

// The "Shipyard"'s Cylon Action: the Locked ship he looked at goes back on top or at the bottom, the other field is null.
@Source(location = Location.SHIPYARD)
public record PlaceLockedShipEvent(int playerNumber, CivilianShip top, CivilianShip bottom) implements PlayerEvent {
}
