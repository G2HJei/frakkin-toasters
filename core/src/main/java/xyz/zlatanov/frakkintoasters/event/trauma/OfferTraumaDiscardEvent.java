package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// "Strange Music"'s discard, offered as it comes: the Final Five cards its look finds may have taken his last token.
public record OfferTraumaDiscardEvent(int playerNumber, int count) implements PlayerEvent {
}
