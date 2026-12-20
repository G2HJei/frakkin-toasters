package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// A New Caprica Crisis Card's "prepare or evacuate 1 civilian ship": the current player picks, and the launch area of
// an evacuation (rule 14.5.2). Built when it runs, from the stacks as they are then.
public record OfferPrepareOrEvacuateEvent(int playerNumber) implements PlayerEvent {
}
