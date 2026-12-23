package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.operation.GameOps;

import java.util.function.Consumer;

// A test's setup through the game ops, so the facts of the journal hold it too.
public record OpsEvent(Consumer<GameOps> change) implements Event {
}
