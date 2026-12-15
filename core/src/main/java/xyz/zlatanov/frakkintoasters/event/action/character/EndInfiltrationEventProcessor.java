package xyz.zlatanov.frakkintoasters.event.action.character;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;


public class EndInfiltrationEventProcessor extends EventProcessor<EndInfiltrationEvent> {

    // Nothing to end when something already did, e.g. a Final Five card that executed her. It isn't the return action, so
    // from the "Brig" she keeps her Skill Cards (FAQ: "Visions").
    @Override
    public Followup process() {
        if (player.isInfiltrating()) {
            ops.player(player.number()).endInfiltration();
        }
        return NONE;
    }
}
