package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class EndCrossroadsPhaseEventProcessor extends EventProcessor<EndCrossroadsPhaseEvent> {

    @Override
    protected boolean isValid() {
        return game.crossroads() != null;
    }

    @Override
    public Followup process() {
        ops.crossroads().end();
        return NONE;
    }
}
