package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// Puts one of a player's trauma tokens back into the pool. Ionian Nebula only.
public record TakeTraumaTokenEvent(int targetPlayerNumber, TraumaToken token) implements SandboxEvent {
}
