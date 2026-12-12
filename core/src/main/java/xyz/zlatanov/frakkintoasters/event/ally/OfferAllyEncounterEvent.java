package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.Event;

// The end of the current player's Movement step under the Ionian Nebula: the encounter with an ally where he stands
// then, after the abilities that end the step, which may have moved him (rule 8.3.6).
public record OfferAllyEncounterEvent() implements Event {
}
