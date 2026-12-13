package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;

// Takes a Destination Card from its deck to those reached, without a jump or the card's effects: the distance grows by
// its distance, and the objective's phases it reaches come as after a jump. It sets up a game far along, e.g. at the
// Ionian Nebula's Crossroads.
public record AddReachedDestinationEvent(DestinationCard card) implements SandboxEvent {
}
