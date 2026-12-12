package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.Event;

// A "You Are Not a Cylon" card shuffled into the Loyalty deck, e.g. before Gaius Baltar's lower result deals one.
public record ShuffleNotACylonInEvent() implements Event {
}
