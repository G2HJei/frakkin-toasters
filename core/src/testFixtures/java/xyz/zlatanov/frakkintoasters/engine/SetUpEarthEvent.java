package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Event;

// Shuffles the Mission deck, as StartGameEvent does in an Earth game. It lives in the tests, so the processor registry
// test doesn't see it.
public record SetUpEarthEvent() implements Event {
}
