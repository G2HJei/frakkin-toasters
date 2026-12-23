package xyz.zlatanov.frakkintoasters.event;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardReveals;

public class ResolveCapricaCrisisCardEventProcessor extends EventProcessor<ResolveCapricaCrisisCardEvent> {

    @Override
    protected boolean isValid() {
        return event.crisisCardToPlay() != null && event.crisisCardToPutAtBottom() != null;
    }

    @Override
    public Followup process() {
        val before = game.turn().crisisCards().size();
        ops.playCrisisCard(event.crisisCardToPlay());
        ops.player(player.number()).placeCrisisCardOnBottom(event.crisisCardToPutAtBottom());
        return allOf(CrisisCardReveals.drawn(game, event.crisisCardToPlay(), player), single(new EndCapricaCrisisEvent(before)));
    }
}
