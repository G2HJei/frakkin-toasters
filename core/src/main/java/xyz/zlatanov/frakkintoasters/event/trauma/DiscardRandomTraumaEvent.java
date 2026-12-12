package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The player discards trauma tokens at random, face down into the pool.
public record DiscardRandomTraumaEvent(int playerNumber, int count) implements PlayerEvent {
}
