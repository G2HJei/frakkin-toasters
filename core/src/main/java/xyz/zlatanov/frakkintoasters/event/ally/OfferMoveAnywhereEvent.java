package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Dr. Sherman Cottle's and Simon O'Neill's move, offered as it comes: the effects before it may have executed or
// revealed him.
public record OfferMoveAnywhereEvent(int playerNumber) implements PlayerEvent {
}
