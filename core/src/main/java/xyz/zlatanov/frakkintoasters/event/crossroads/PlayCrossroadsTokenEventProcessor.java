package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class PlayCrossroadsTokenEventProcessor extends EventProcessor<PlayCrossroadsTokenEvent> {

    @Override
    protected boolean isValid() {
        var crossroads = game.crossroads();
        return crossroads != null && crossroads.step() == CrossroadsStep.PICKS
                && crossroads.cards().containsKey(player.number())
                && !crossroads.tokens().containsKey(player.number())
                && event.token() != null && player.trauma().contains(event.token());
    }

    @Override
    public Followup process() {
        ops.crossroads().playToken(player.number(), event.token());
        return NONE;
    }
}
