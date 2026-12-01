package xyz.zlatanov.frakkintoasters.event.placeholder;

import xyz.zlatanov.frakkintoasters.event.Event;

import java.util.List;

// Several players decide at once: each answers his own decisions in their order, the players in any order. Every
// decision is secret, and an answer changes only what is its own player's. See agents/engine.md.
public record SimultaneousDecisionsEvent(List<PlayerDecisionEvent<?>> decisions) implements Event {

    public SimultaneousDecisionsEvent {
        decisions = List.copyOf(decisions);
    }
}
