package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class SetUpNewCapricaEventProcessor extends EventProcessor<SetUpNewCapricaEvent> {

    @Override
    public Followup process() {
        ops.setUpNewCaprica();
        return Followup.NONE;
    }
}
