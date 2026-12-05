package xyz.zlatanov.frakkintoasters.event.mission;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class TurnMissionFaceDownEventProcessor extends EventProcessor<TurnMissionFaceDownEvent> {

    @Override
    protected boolean isValid() {
        return game.missions().active() != null && !game.missions().activeFaceDown();
    }

    @Override
    public Followup process() {
        ops.missions().turnFaceDown();
        return Followup.NONE;
    }
}
