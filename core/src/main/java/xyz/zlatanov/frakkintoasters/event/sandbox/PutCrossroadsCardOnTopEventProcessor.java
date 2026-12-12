package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

public class PutCrossroadsCardOnTopEventProcessor extends EventProcessor<PutCrossroadsCardOnTopEvent> {

    @Override
    protected boolean isValid() {
        return event.card() != null && game.decks().deck(DeckId.CROSSROADS).cards().contains(event.card());
    }

    @Override
    public Followup process() {
        ops.sandbox().stackOnTop(DeckId.CROSSROADS, event.card());
        return Followup.NONE;
    }
}
