package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.board.Location;

// Places or removes occupation forces until that many stand on a location of their track, 4 on the board in all.
public record SetOccupationForcesEvent(Location location, int count) implements SandboxEvent {
}
