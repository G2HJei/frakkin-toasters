package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class TakeDestinyCardsEventProcessor extends EventProcessor<TakeDestinyCardsEvent> {

    @Override
    protected boolean isValid() {
        return event.count() > 0 && player.character() != null;
    }

    // An empty Destiny deck is built anew, as "Glimpse the Face of God" draws from it.
    @Override
    public Followup process() {
        ops.player(player.number()).drawFromDestinyDeck(event.count());
        return Followup.NONE;
    }
}
