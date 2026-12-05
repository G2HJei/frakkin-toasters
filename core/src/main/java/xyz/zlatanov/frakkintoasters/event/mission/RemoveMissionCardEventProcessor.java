package xyz.zlatanov.frakkintoasters.event.mission;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED;

public class RemoveMissionCardEventProcessor extends EventProcessor<RemoveMissionCardEvent> {

    @Override
    protected boolean isValid() {
        return game.missions().active() != null;
    }

    // Face down, it is shuffled back into the deck; face up with a distance, it goes next to the Objective Card; any
    // other goes face up onto the discard pile.
    @Override
    public Followup process() {
        val missions = game.missions();
        if (missions.activeFaceDown()) {
            ops.missions().shuffleBack();
        } else if (missions.outcome() == PASSED && missions.active().distance() > 0) {
            ops.missions().reach();
        } else {
            ops.missions().discard();
        }
        return Followup.NONE;
    }
}
