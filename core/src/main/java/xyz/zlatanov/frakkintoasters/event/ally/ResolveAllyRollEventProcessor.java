package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ResolveAllyRollEventProcessor extends EventProcessor<ResolveAllyRollEvent> {

    @Override
    public Followup process() {
        return AllyCardFollowups.rollResult(event.card(), game.turn().dieRoll().result());
    }
}
