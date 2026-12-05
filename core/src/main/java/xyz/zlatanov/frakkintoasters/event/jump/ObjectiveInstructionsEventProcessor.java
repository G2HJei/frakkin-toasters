package xyz.zlatanov.frakkintoasters.event.jump;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class ObjectiveInstructionsEventProcessor extends EventProcessor<ObjectiveInstructionsEvent> {

    @Override
    protected boolean isValid() {
        return event.distanceBefore() >= 0 && event.distanceBefore() <= game.distanceTraveled();
    }

    @Override
    public Followup process() {
        val distance = game.objective().sleeperAgentDistance();
        val crossed = event.distanceBefore() < distance && game.distanceTraveled() >= distance;
        return crossed ? single(new SleeperAgentPhaseEvent()) : NONE;
    }
}
