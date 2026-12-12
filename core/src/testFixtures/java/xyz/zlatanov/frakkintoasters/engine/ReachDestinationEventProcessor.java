package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ReachDestinationEventProcessor extends EventProcessor<ReachDestinationEvent> {

    @Override
    public Followup process() {
        ops.galactica().reachDestination(event.card());
        return Followup.NONE;
    }
}
