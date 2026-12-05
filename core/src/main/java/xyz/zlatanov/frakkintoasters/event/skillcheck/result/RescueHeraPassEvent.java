package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.event.Event;

// "Rescue Hera" passed: every human player who has no miracle token gets one.
public record RescueHeraPassEvent() implements Event {
}
