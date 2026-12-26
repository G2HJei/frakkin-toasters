package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;

// The card or ability played first in the window has resolved, so whoever can still play something there is asked again.
// Only a game that doesn't wait for interrupt cards (GameOptions.waitForInterrupts) does. See agents/interrupts.md.
public record ReopenInterruptWindowEvent(InterruptWindow window) implements Event {
}
