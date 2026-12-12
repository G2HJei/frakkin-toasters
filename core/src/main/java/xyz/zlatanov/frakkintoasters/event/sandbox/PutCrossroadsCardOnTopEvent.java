package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;

// Stacks the Crossroads deck, which the phase deals from its top.
public record PutCrossroadsCardOnTopEvent(CrossroadsCard card) implements SandboxEvent {
}
