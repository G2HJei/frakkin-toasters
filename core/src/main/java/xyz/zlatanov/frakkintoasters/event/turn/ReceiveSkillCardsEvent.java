package xyz.zlatanov.frakkintoasters.event.turn;

import xyz.zlatanov.frakkintoasters.event.Event;

// The Receive Skills step's draw after the trauma token of "Sickbay" or the "Brig" (rule 8.2.1), which may have ended
// the turn.
public record ReceiveSkillCardsEvent() implements Event {
}
