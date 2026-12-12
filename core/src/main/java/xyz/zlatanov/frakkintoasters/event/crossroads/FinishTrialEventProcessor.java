package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class FinishTrialEventProcessor extends EventProcessor<FinishTrialEvent> {

    @Override
    public Followup process() {
        ops.crossroads().boxTokens();
        // nobody would draw a Crisis Card or bring the fleet to its last jump (choices.md)
        return game.players().stream().noneMatch(PlayerView::isHuman) ? single(new CylonsWinEvent()) : NONE;
    }
}
