package xyz.zlatanov.frakkintoasters.event.deck;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

public class PlaceCrisisCardsEventProcessor extends EventProcessor<PlaceCrisisCardsEvent> {

    @Override
    public Followup process() {
        ops.player(event.playerNumber()).putBack(DeckId.CRISIS, event.top(), event.bottom());
        return Followup.NONE;
    }
}
