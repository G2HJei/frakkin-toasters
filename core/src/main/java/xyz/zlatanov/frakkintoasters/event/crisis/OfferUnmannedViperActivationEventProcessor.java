package xyz.zlatanov.frakkintoasters.event.crisis;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import static xyz.zlatanov.frakkintoasters.event.ActivateViperEventProcessor.canActivateUnmanned;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.optional;

public class OfferUnmannedViperActivationEventProcessor extends EventProcessor<OfferUnmannedViperActivationEvent> {

    @Override
    public Followup process() {
        // A CAG who is piloting may activate an unmanned viper too (rule 11.1 only bars another player's piloted ship),
        // which ActivateViperEvent would take as his own.
        return !canActivateUnmanned(game) ? NONE
                : optional(player.number(), new PlayerDecisionEvent<>(player.number(), ActivateUnmannedViperEvent.class));
    }
}
