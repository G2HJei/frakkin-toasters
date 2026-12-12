package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

public class OfferMoveAnywhereEventProcessor extends EventProcessor<OfferMoveAnywhereEvent> {

    @Override
    public Followup process() {
        return player.character() == null || MoveAnywhereEventProcessor.destinations(game, player).isEmpty()
                ? Followup.NONE
                : Followup.single(new PlayerDecisionEvent<>(player.number(), MoveAnywhereEvent.class));
    }
}
