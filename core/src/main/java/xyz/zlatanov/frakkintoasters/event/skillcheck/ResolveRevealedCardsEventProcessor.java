package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ResolveRevealedCardsEventProcessor extends EventProcessor<ResolveRevealedCardsEvent> {

    @Override
    protected boolean isValid() {
        return game.activeSkillCheck() != null && game.activeSkillCheck().cardsDivided();
    }

    @Override
    public Followup process() {
        return ShuffleAndDivideCardsEventProcessor.resolveCards(game);
    }
}
