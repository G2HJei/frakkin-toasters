package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.Event;

// A new ally for one that left the board other than by an encounter (rule 7.5.1).
public record ReplaceAllyEvent() implements Event {
}
