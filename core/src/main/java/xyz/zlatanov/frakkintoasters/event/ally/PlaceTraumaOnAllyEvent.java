package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

// One of his trauma tokens, face down, on the ally he drew (rules 7.5.1, 8.3.6.1).
public record PlaceTraumaOnAllyEvent(int playerNumber, AllyCard card, TraumaToken token) implements PlayerEvent {
}
