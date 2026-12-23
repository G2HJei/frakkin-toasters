package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.Event;

// Everyone picked: the cards are discarded, faceup.
public record DiscardPickedCardsEvent() implements Event {
}
