package xyz.zlatanov.frakkintoasters.event.placeholder;

import xyz.zlatanov.frakkintoasters.event.Event;

import java.util.List;

// Several players decide at once: each answers his own decisions in their order, the players in any order. The decisions
// are all secret or all open, and an answer changes only what is its own player's, but what is played first in an
// interrupt window, which leaves only passes where the game doesn't wait for everyone (GameOptions.waitForInterrupts).
// See agents/engine.md.
public record SimultaneousDecisionsEvent(List<PlayerDecisionEvent<?>> decisions) implements Event {

    public SimultaneousDecisionsEvent {
        decisions = List.copyOf(decisions);
    }
}
