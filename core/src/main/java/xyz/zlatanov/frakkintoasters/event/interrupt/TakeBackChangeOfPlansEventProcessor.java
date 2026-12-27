package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class TakeBackChangeOfPlansEventProcessor extends EventProcessor<TakeBackChangeOfPlansEvent> {

    @Override
    protected boolean isValid() {
        return KeepChangeOfPlansEventProcessor.played(game, player.number());
    }

    // The card may have closed the window to another holder before he answered (GameOptions.waitForInterrupts), or won
    // the tie with his, so the window asks again.
    @Override
    public Followup process() {
        ops.interrupts().returnToHand(KeepChangeOfPlansEventProcessor.besideIntolerant(game).orElseThrow());
        return OpenInterruptWindowEventProcessor.askAgain(game);
    }
}
