package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.PlaceRebelBasestarEventProcessor;

public class SetRebelBasestarEventProcessor extends EventProcessor<SetRebelBasestarEvent> {

    @Override
    protected boolean isValid() {
        return event.allegiance() != null && PlaceRebelBasestarEventProcessor.canPlace(game);
    }

    @Override
    public Followup process() {
        ops.placeRebelBasestar(event.allegiance());
        return Followup.NONE;
    }
}
