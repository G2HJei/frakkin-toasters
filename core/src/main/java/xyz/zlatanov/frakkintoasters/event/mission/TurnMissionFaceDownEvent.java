package xyz.zlatanov.frakkintoasters.event.mission;

import xyz.zlatanov.frakkintoasters.event.Event;

// A failed distance mission is turned face down on "Active Mission" and counts nothing (rule 9.9.3.3).
public record TurnMissionFaceDownEvent() implements Event {
}
