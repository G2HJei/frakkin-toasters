package xyz.zlatanov.frakkintoasters.event.sandbox;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.state.view.NewCapricaBoardView.OCCUPATION_TRACK;

public class SetOccupationForcesEventProcessor extends EventProcessor<SetOccupationForcesEvent> {

    @Override
    protected boolean isValid() {
        val board = game.boards().newCaprica();
        if (!board.inPlay() || event.location() == null || !OCCUPATION_TRACK.contains(event.location())) {
            return false;
        }
        val there = board.occupationForces(event.location());
        return event.count() >= 0 && event.count() != there && event.count() <= there + board.occupationForcesInSupply();
    }

    @Override
    public Followup process() {
        val there = game.boards().newCaprica().occupationForces(event.location());
        for (int i = there; i < event.count(); i++) {
            ops.newCaprica().placeOccupationForce(event.location());
        }
        for (int i = there; i > event.count(); i--) {
            ops.newCaprica().destroyOccupationForce(event.location());
        }
        return Followup.NONE;
    }
}
