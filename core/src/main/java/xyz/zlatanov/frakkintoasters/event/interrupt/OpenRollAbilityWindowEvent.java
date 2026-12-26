package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;

// Asks the players who have a character ability for the window's die roll whether they use it, after the window's cards.
// A game that waits for interrupt cards (GameOptions.waitForInterrupts) asks for both at once, in OpenInterruptWindowEvent.
public record OpenRollAbilityWindowEvent(InterruptWindow window) implements Event {
}
