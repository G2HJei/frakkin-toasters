package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class SkipPrepareForJumpStepEventProcessor extends EventProcessor<SkipPrepareForJumpStepEvent> {

    // Once is enough: the step looks for the fact.
    @Override
    public Followup process() {
        if (!game.turn().prepareForJumpSkipped()) {
            ops.skipPrepareForJump();
        }
        return Followup.NONE;
    }
}
