package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ReopenInterruptWindowEventProcessor extends EventProcessor<ReopenInterruptWindowEvent> {

    @Override
    protected boolean isValid() {
        return event.window() != null && game.turn().interruptWindow().isEmpty();
    }

    // The window before a die roll starts none again: the cards and abilities that resolved stay on the one under way.
    @Override
    public Followup process() {
        return OpenInterruptWindowEventProcessor.ask(game, ops, event.window());
    }
}
