package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.lose;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.POPULATION;

public class KeepTabsOnVisitorFailResultEventProcessor extends EventProcessor<KeepTabsOnVisitorFailResultEvent> {

    private static final int HIGHEST_ROLL_TO_LOSE = 4;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.KEEP_TABS_ON_VISITOR, result -> result <= HIGHEST_ROLL_TO_LOSE);

    @Override
    public Followup process() {
        return game.turn().dieRoll().result() <= HIGHEST_ROLL_TO_LOSE
                ? single(lose(POPULATION, 2))
                : NONE;
    }
}
