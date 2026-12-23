package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.discardExactly;

public class PickOwedDiscardsEventProcessor extends EventProcessor<PickOwedDiscardsEvent> {

    @Override
    public Followup process() {
        val owed = game.turn().owedDiscards();
        ops.settleDiscards();
        return SimultaneousDiscards.pick(playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(player -> owed.containsKey(player.number()) && !player.skillCards().isEmpty())
                .toList(), player -> discardExactly(owed.get(player.number())));
    }
}
