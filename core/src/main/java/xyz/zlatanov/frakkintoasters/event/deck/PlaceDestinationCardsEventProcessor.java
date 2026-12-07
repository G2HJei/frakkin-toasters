package xyz.zlatanov.frakkintoasters.event.deck;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;

public class PlaceDestinationCardsEventProcessor extends EventProcessor<PlaceDestinationCardsEvent> {

    @Override
    public Followup process() {
        ops.player(event.playerNumber()).putBack(DeckId.DESTINATION, event.top(), event.bottom());
        return Followup.NONE;
    }
}
