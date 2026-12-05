package xyz.zlatanov.frakkintoasters.event.mission;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;

// The check of the card on "Active Mission" is over: its pass or fail effects follow.
public record MissionResolvedEvent(MissionOutcome outcome) implements Event {
}
