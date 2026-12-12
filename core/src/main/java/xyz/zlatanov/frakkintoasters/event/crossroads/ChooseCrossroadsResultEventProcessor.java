package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

public class ChooseCrossroadsResultEventProcessor extends EventProcessor<ChooseCrossroadsResultEvent> {

    @Override
    protected boolean isValid() {
        val crossroads = game.crossroads();
        return crossroads != null && (event.result() == BENEVOLENT || event.result() == ANTAGONISTIC)
                && crossroads.revealed().contains(player.number())
                && !crossroads.tokens().containsKey(player.number())
                && !crossroads.results().containsKey(player.number());
    }

    @Override
    public Followup process() {
        ops.crossroads().chooseResult(player.number(), event.result());
        return new CrossroadsCardFollowups(game, player.number()).result(game.crossroads().cards().get(player.number()), event.result());
    }
}
