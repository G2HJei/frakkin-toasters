package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// Dr. Sherman Cottle's and Simon O'Neill's move: to any location, without a discard, and outside the Movement step,
// so it encounters no ally (rule 8.3.6.2).
public record MoveAnywhereEvent(int playerNumber, Location destination) implements PlayerEvent {
}
