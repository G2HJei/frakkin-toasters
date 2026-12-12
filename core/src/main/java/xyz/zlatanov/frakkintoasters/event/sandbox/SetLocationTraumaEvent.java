package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// Puts a trauma token of that kind from the pool on "Sickbay" or the "Brig", the one there going back. Ionian Nebula
// only.
public record SetLocationTraumaEvent(Location location, TraumaToken token) implements SandboxEvent {
}
