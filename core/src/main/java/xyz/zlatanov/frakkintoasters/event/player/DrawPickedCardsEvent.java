package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.Event;

// Everyone picked: whoever still waits for his cards gets them, one after the other in turn order from the current player.
// A player whose cards ran out picks again.
public record DrawPickedCardsEvent() implements Event {
}
