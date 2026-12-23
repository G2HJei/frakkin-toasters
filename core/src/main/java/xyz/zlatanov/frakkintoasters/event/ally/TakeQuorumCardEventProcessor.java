package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;

import java.util.ArrayList;
import java.util.Comparator;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class TakeQuorumCardEventProcessor extends EventProcessor<TakeQuorumCardEvent> {

    @Override
    protected boolean isValid() {
        if (event.bottom() == null || event.card() == null || !player.isHuman()) {
            return false;
        }
        val taken = new ArrayList<>(event.bottom());
        taken.add(event.card());
        val top = new ArrayList<>(ConsiderQuorumCardsEventProcessor.top(game));
        taken.sort(Comparator.naturalOrder());
        top.sort(Comparator.naturalOrder());
        return taken.equals(top);
    }

    // He plays the card he keeps at once, through its event, as a held card is played ("Popular Influence").
    @Override
    public Followup process() {
        val allyOps = ops.allies();
        allyOps.takeTopQuorumCards(ConsiderQuorumCardsEventProcessor.top(game).size());
        allyOps.putQuorumCardsAtBottom(event.bottom());
        ops.player(player.number()).holdQuorumCard(event.card());
        return single(QuorumCardPlays.play(game, player, event.card()));
    }
}
