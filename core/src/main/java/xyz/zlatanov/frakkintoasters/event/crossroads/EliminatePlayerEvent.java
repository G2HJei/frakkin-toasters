package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.Event;

// His execution's steps without a new character, then out of the game (rule 15.4.1.1).
public record EliminatePlayerEvent(int eliminatedPlayerNumber) implements Event {
}
