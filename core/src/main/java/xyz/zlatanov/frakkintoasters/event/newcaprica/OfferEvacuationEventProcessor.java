package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEventProcessor.evacuations;

public class OfferEvacuationEventProcessor extends EventProcessor<OfferEvacuationEvent> {

    // With no Prepared ship the icon does nothing (choices.md).
    @Override
    public Followup process() {
        val options = evacuations(game, player.number());
        return options.isEmpty() ? NONE : one(options.toArray(Event[]::new));
    }
}
