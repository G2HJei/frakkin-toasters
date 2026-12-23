package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class TakeBackChangeOfPlansEventProcessor extends EventProcessor<TakeBackChangeOfPlansEvent> {

    @Override
    protected boolean isValid() {
        return KeepChangeOfPlansEventProcessor.played(game, player.number());
    }

    @Override
    public Followup process() {
        ops.interrupts().returnToHand(KeepChangeOfPlansEventProcessor.besideIntolerant(game).orElseThrow());
        return single(new CloseInterruptWindowEvent());
    }
}
