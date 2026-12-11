package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.gain;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.MORALE;

public class MajorVictoryResultEventProcessor extends EventProcessor<MajorVictoryResultEvent> {

    private static final int LOWEST_ROLL_FOR_MORALE = 5;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.MAJOR_VICTORY, result -> result >= LOWEST_ROLL_FOR_MORALE);

    @Override
    public Followup process() {
        return game.turn().dieRoll().result() >= LOWEST_ROLL_FOR_MORALE
                ? single(gain(MORALE, 1))
                : NONE;
    }
}
