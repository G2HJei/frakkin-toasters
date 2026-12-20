package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Source;

import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.ESTABLISH_SANITATION;

// This turn has no Prepare for Jump step, as after "Breeder's Canyon"'s Cylon Action.
@Source(crisisCard = ESTABLISH_SANITATION)
public record SkipPrepareForJumpStepEvent() implements Event {
}
