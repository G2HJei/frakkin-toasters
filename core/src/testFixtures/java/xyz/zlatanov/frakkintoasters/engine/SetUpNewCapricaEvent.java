package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Event;

// Sets the New Caprica Crisis deck aside, shuffled, as StartGameEvent does in a New Caprica game. It lives in the tests,
// so the processor registry test doesn't see it.
public record SetUpNewCapricaEvent() implements Event {
}
