package xyz.zlatanov.frakkintoasters.event.mission;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.jump.ObjectiveInstructionsEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class MissionResolvedEventProcessor extends EventProcessor<MissionResolvedEvent> {

    @Override
    protected boolean isValid() {
        return event.outcome() != null && game.missions().active() != null && game.missions().outcome() == null;
    }

    // A passed distance mission counts at once (rule 9.9.3.3), so crossing 4 starts the Sleeper Agent phase, as
    // "Legendary Discovery" does. Crossing the final distance waits for the next jump (rule 12.4.5).
    @Override
    public Followup process() {
        val before = game.distanceTraveled();
        ops.missions().resolve(event.outcome());
        return game.distanceTraveled() > before ? single(new ObjectiveInstructionsEvent(before)) : NONE;
    }
}
