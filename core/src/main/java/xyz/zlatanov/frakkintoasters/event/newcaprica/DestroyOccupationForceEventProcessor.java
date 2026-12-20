package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class DestroyOccupationForceEventProcessor extends EventProcessor<DestroyOccupationForceEvent> {

    @Override
    protected boolean isValid() {
        return event.location() != null && game.boards().newCaprica().occupationForces(event.location()) > 0;
    }

    @Override
    public Followup process() {
        ops.newCaprica().destroyOccupationForce(event.location());
        return Followup.NONE;
    }
}
