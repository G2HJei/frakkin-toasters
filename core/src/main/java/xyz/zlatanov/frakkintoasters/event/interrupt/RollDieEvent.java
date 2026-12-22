package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;

// The player of the roll the window before it started (DieRollView.roller()) rolls its die, or rerolls it. Queue it through
// FollowupUtils.rollDie, so the windows around it open.
public record RollDieEvent() implements Event {
}
