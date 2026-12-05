package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.board.Allegiance;

// Puts the Rebel Basestar in play on that side, or turns its marker, as "Cylon Civil War" does. Earth only.
public record SetRebelBasestarEvent(Allegiance allegiance) implements SandboxEvent {
}
