package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;

// Ionian Nebula only: an ally from the deck onto its location, with an unseen pool token, whether it fits or not.
public record PlaceAllyEvent(AllyCard card) implements SandboxEvent {
}
