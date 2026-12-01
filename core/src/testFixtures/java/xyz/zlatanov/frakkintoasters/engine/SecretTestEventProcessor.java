package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class SecretTestEventProcessor extends EventProcessor<SecretTestEvent> {

    @Override
    protected boolean isValid() {
        return true;
    }

    @Override
    public Followup process() {
        return NONE;
    }
}
