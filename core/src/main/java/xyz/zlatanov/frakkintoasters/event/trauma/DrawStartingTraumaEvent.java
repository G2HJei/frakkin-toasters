package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// A player's 3 trauma tokens at the setup (rule A3.10), and a new character's after an execution (rule 7.6).
public record DrawStartingTraumaEvent(int playerNumber) implements PlayerEvent {
}
