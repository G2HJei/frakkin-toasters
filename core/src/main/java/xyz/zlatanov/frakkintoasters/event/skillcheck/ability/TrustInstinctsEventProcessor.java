package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class TrustInstinctsEventProcessor extends EventProcessor<TrustInstinctsEvent> {

    @Override
    public Followup process() {
        // "Resolve Skill Check Abilities on these cards": DetermineSkillCheckAbilitiesOrderEvent, queued after each ability,
        // offers them with the ones left.
        ops.skillCheck().playFromDestinyDeck(2, true);
        return NONE;
    }
}
