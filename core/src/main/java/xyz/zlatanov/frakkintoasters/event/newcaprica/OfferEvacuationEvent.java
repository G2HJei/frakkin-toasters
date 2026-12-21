package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// A Crisis Card's evacuation icon once Galactica is in orbit: the current player moves the top Prepared ship to a viper
// launch area he picks (rule 14.5.2). Built when it runs, as an icon before it may have emptied the stack.
public record OfferEvacuationEvent(int playerNumber) implements PlayerEvent {
}
