package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.Collections;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;

public class ActivateOccupationForcesEventProcessor extends EventProcessor<ActivateOccupationForcesEvent> {

    @Override
    protected boolean isValid() {
        return game.boards().newCaprica().inPlay();
    }

    // Every token moves one space, and each one that leaves the board destroys a ship. Only a board without a token when
    // the activation begins gets a new one, not one that its moves emptied (choices.md).
    @Override
    public Followup process() {
        if (game.boards().newCaprica().occupationForcesInPlay() == 0) {
            return single(new PlaceOccupationForceEvent(OCCUPATION_AUTHORITY));
        }
        val left = ops.newCaprica().advanceOccupationForces();
        return all(Collections.nCopies(left, new DestroyStackedShipEvent()).toArray(Event[]::new));
    }
}
