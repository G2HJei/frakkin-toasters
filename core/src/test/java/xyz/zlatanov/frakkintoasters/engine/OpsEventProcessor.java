package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class OpsEventProcessor extends EventProcessor<OpsEvent> {

    @Override
    public Followup process() {
        event.change().accept(ops);
        return Followup.NONE;
    }
}
