package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;

public class SetLocationTraumaEventProcessor extends EventProcessor<SetLocationTraumaEvent> {

    @Override
    protected boolean isValid() {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA && event.token() != null
                && (event.location() == SICKBAY || event.location() == BRIG)
                && (game.trauma().pool().get(event.token()) > 0 || game.trauma().on(event.location()) == event.token());
    }

    @Override
    public Followup process() {
        ops.sandbox().setLocationTrauma(event.location(), event.token());
        return Followup.NONE;
    }
}
