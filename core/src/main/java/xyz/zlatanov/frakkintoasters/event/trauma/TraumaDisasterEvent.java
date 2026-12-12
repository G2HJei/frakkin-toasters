package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The player drew a disaster (rule 4.5.3), with the tokens left of his draw.
public record TraumaDisasterEvent(int playerNumber, int left) implements PlayerEvent {
}
