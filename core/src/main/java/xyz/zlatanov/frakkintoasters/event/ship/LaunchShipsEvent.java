package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

// One basestar launches raiders or heavy raiders: its part of the current player's choice of which ships aren't placed
// when there are too few for both basestars (rule 11.4.2.3)
public record LaunchShipsEvent(int basestarId, ShipType shipType, int count) implements Event {
}
