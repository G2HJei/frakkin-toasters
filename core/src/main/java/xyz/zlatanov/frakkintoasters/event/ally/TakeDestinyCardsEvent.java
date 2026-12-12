package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Caprica Six's lower result: the top cards of the Destiny deck into the player's hand.
public record TakeDestinyCardsEvent(int playerNumber, int count) implements PlayerEvent {
}
