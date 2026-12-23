package xyz.zlatanov.frakkintoasters.event.turn;

import xyz.zlatanov.frakkintoasters.event.Event;

// The current player's own ability at the end of his Movement step: Ellen Tigh's "Politically Adroit" or Romo Lampkin's
// "Kleptomania".
public record EndOfMovementAbilitiesEvent() implements Event {
}
