package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class SetUpEarthEventProcessor extends EventProcessor<SetUpEarthEvent> {

    @Override
    public Followup process() {
        ops.setUpEarth();
        return Followup.NONE;
    }
}
