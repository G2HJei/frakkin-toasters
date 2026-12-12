package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// "Collateral Damage": the attacking player destroys up to 3 raiders in the damaged basestar's area (rule A2.5.10).
// Raiders are all alike, so he picks how many.
public record CollateralDamageEvent(int playerNumber, Location area, int count) implements PlayerEvent {
}
