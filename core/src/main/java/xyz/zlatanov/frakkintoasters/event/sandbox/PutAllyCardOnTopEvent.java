package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;

// Ionian Nebula only: the next ally drawn, as long as it fits.
public record PutAllyCardOnTopEvent(AllyCard card) implements SandboxEvent {
}
