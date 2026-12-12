package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.Event;

// The Crossroads phase (rule 15): it interrupts the current player's turn, which goes on after it.
public record CrossroadsPhaseEvent() implements Event {
}
