package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView;

public class PlaceOccupationForceEventProcessor extends EventProcessor<PlaceOccupationForceEvent> {

    @Override
    protected boolean isValid() {
        return game.boards().newCaprica().inPlay() && event.location() != null
                && NewCapricaBoardView.OCCUPATION_TRACK.contains(event.location());
    }

    @Override
    public Followup process() {
        ops.newCaprica().placeOccupationForce(event.location());
        return Followup.NONE;
    }
}
