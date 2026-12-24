package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.OwedDraw;

public class OweDrawEventProcessor extends EventProcessor<OweDrawEvent> {

    @Override
    protected boolean isValid() {
        return event.count() > 0;
    }

    @Override
    public Followup process() {
        ops.oweDraw(player.number(), new OwedDraw(event.count(), event.optional()));
        return Followup.NONE;
    }
}
