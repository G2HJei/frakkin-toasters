package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The player draws trauma tokens from the pool one by one (rule 4.5.3).
public record DrawTraumaEvent(int playerNumber, int count) implements PlayerEvent {
}
