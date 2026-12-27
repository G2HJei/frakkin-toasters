package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;

// What was played in the window has resolved, so whoever can still play something there is asked again. See
// agents/interrupts.md.
public record ReopenInterruptWindowEvent(InterruptWindow window) implements Event {
}
