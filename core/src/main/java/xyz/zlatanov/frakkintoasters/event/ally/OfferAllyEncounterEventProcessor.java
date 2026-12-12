package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

public class OfferAllyEncounterEventProcessor extends EventProcessor<OfferAllyEncounterEvent> {

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA;
    }

    @Override
    public Followup process() {
        return game.turn().endedEarly() ? Followup.NONE : EncounterAllyEventProcessor.offer(game, game.currentPlayer());
    }
}
