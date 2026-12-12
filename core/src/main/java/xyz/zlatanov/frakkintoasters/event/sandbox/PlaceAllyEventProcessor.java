package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

public class PlaceAllyEventProcessor extends EventProcessor<PlaceAllyEvent> {

    @Override
    protected boolean isValid() {
        return event.card() != null && game.decks().deck(DeckId.ALLY).cards().contains(event.card())
                && game.inPlay(event.card().location());
    }

    @Override
    public Followup process() {
        ops.sandbox().stackOnTop(DeckId.ALLY, event.card());
        ops.allies().place(ops.allies().draw(), null);
        ops.trauma().placeOnAlly(event.card());
        return Followup.NONE;
    }
}
