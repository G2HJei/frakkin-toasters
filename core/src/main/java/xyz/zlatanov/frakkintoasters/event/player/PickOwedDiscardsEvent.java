package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.Event;

// The players who owe a discard pick their cards at once.
public record PickOwedDiscardsEvent() implements Event {
}
