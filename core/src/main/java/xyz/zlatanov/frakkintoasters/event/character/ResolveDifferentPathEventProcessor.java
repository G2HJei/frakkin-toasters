package xyz.zlatanov.frakkintoasters.event.character;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardFollowups;

public class ResolveDifferentPathEventProcessor extends EventProcessor<ResolveDifferentPathEvent> {

    @Override
    protected boolean isValid() {
        val cards = game.turn().crisisCards();
        return event.card() != null && !cards.isEmpty() && cards.getLast() == event.card();
    }

    @Override
    public Followup process() {
        return new CrisisCardFollowups(game).differentPath();
    }
}
