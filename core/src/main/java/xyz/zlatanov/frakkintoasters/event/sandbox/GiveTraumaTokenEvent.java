package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// Gives a player a benevolent or antagonistic trauma token out of the pool. Ionian Nebula only.
public record GiveTraumaTokenEvent(int targetPlayerNumber, TraumaToken token) implements SandboxEvent {
}
