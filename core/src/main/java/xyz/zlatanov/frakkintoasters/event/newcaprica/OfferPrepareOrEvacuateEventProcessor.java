package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.EvacuateCivilianShipEventProcessor.evacuations;
import static xyz.zlatanov.frakkintoasters.event.newcaprica.PrepareCivilianShipEventProcessor.canPrepare;

public class OfferPrepareOrEvacuateEventProcessor extends EventProcessor<OfferPrepareOrEvacuateEvent> {

    // Only what can happen: preparing needs a Locked ship, evacuating Galactica in orbit and a Prepared ship; with
    // neither nothing happens, and with one way alone nobody is asked (choices.md).
    @Override
    public Followup process() {
        val options = new ArrayList<Event>();
        if (canPrepare(game)) {
            options.add(new PrepareCivilianShipEvent(player.number()));
        }
        options.addAll(evacuations(game, player.number()));
        return switch (options.size()) {
            case 0 -> NONE;
            case 1 -> single(options.getFirst());
            default -> one(options.toArray(Event[]::new));
        };
    }
}
