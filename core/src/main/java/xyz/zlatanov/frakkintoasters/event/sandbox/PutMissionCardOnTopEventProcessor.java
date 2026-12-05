package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

// Earth only: a Kobol game has no Mission deck, so the card isn't in it.
public class PutMissionCardOnTopEventProcessor extends EventProcessor<PutMissionCardOnTopEvent> {

    @Override
    protected boolean isValid() {
        return event.card() != null && game.decks().deck(DeckId.MISSION).cards().contains(event.card());
    }

    @Override
    public Followup process() {
        ops.sandbox().stackOnTop(DeckId.MISSION, event.card());
        return Followup.NONE;
    }
}
