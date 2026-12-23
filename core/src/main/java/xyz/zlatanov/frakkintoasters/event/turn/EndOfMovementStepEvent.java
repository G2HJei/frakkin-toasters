package xyz.zlatanov.frakkintoasters.event.turn;

import xyz.zlatanov.frakkintoasters.event.Event;

// The current player's Movement step is over. Queued only for what acts then: an ability (EndOfMovementAbilitiesEvent) and,
// under the Ionian Nebula, the encounter with an ally.
public record EndOfMovementStepEvent() implements Event {
}
