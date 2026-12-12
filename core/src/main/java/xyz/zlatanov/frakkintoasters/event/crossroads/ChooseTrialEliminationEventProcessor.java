package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;

public class ChooseTrialEliminationEventProcessor extends EventProcessor<ChooseTrialEliminationEvent> {

    @Override
    protected boolean isValid() {
        return game.crossroads() != null && game.crossroads().step() == CrossroadsStep.TRIAL
                && player.number() == TrialEventProcessor.picker(game)
                && TrialEventProcessor.tied(game).stream()
                .filter(tied -> CrossroadsSides.onHumanSide(game, tied))
                .anyMatch(tied -> tied.number() == event.eliminatedPlayerNumber());
    }

    @Override
    public Followup process() {
        return TrialEventProcessor.eliminations(game, event.eliminatedPlayerNumber());
    }
}
