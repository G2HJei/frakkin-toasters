package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

public class DealStartingAlliesEventProcessor extends EventProcessor<DealStartingAlliesEvent> {

    static final int STARTING_ALLIES = 3;

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA;
    }

    @Override
    public Followup process() {
        for (int i = 0; i < STARTING_ALLIES; i++) {
            DrawAllyEventProcessor.drawFitting(game, ops, null).ifPresent(card -> ops.trauma().placeOnAlly(card));
        }
        return Followup.NONE;
    }
}
