package xyz.zlatanov.frakkintoasters.event.crisis;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class LetCrisisCardStandEventProcessor extends EventProcessor<LetCrisisCardStandEvent> {

    @Override
    protected boolean isValid() {
        return event.card() != null;
    }

    @Override
    public Followup process() {
        return CrisisCardReveals.stands(game, event.card(), game.currentPlayer());
    }
}
