package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.operation.TestOps;

public class FillTraumaPoolEventProcessor extends EventProcessor<FillTraumaPoolEvent> {

    @Override
    public Followup process() {
        TestOps.fillTraumaPool(ops, event.benevolent(), event.antagonistic(), event.disaster());
        return Followup.NONE;
    }
}
