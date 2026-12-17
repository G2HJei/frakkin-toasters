package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class OfferTraumaDiscardEventProcessor extends EventProcessor<OfferTraumaDiscardEvent> {

    @Override
    protected boolean isValid() {
        return event.count() > 0;
    }

    @Override
    public Followup process() {
        return DiscardTraumaEventProcessor.offer(game, player.number(), event.count());
    }
}
