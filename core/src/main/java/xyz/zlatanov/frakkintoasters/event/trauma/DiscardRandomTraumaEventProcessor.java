package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor.hasTrauma;

public class DiscardRandomTraumaEventProcessor extends EventProcessor<DiscardRandomTraumaEvent> {

    @Override
    protected boolean isValid() {
        return event.count() > 0 && hasTrauma(game, player.number());
    }

    @Override
    public Followup process() {
        ops.trauma().discardRandom(player.number(), event.count());
        return NONE;
    }
}
