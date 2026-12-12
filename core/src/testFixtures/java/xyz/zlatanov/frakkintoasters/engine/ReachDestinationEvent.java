package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;

// The fleet reaches a destination without its effects or the objective's instructions: a script's way to a distance.
public record ReachDestinationEvent(DestinationCard card) implements Event {
}
