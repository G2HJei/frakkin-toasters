package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class OweDiscardEventProcessor extends EventProcessor<OweDiscardEvent> {

    @Override
    protected boolean isValid() {
        return event.count() > 0;
    }

    @Override
    public Followup process() {
        ops.oweDiscard(player.number(), event.count());
        return Followup.NONE;
    }
}
