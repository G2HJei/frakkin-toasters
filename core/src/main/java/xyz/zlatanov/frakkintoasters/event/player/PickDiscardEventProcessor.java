package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class PickDiscardEventProcessor extends EventProcessor<PickDiscardEvent> {

    @Override
    protected boolean isValid() {
        return holdsSkillCards(event.cards())
                && DiscardSkillCardsEventProcessor.meetsDiscardLimit(player, event.cards(), event.discardLimit());
    }

    @Override
    public Followup process() {
        ops.pickDiscard(player.number(), event.cards());
        return Followup.NONE;
    }
}
