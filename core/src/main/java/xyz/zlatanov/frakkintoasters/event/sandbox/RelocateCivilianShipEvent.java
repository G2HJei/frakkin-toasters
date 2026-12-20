package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;

// Moves a civilian ship between its pile, a space area of Galactica and the New Caprica board's two stacks, onto the top
// of a pile or stack. The location names the space area, none for a pile or stack.
public record RelocateCivilianShipEvent(int shipId, ShipZone to, Location location) implements SandboxEvent {
}
