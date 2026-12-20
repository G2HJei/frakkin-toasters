package xyz.zlatanov.frakkintoasters.event.deck;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class PlaceCrisisCardsEventProcessor extends EventProcessor<PlaceCrisisCardsEvent> {

    // back on the deck they came from: the set-aside New Caprica deck at the jump that begins its phase
    @Override
    public Followup process() {
        ops.player(event.playerNumber()).putBack(game.crisisDeckToLookAt(), event.top(), event.bottom());
        return Followup.NONE;
    }
}
