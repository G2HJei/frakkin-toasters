package xyz.zlatanov.frakkintoasters.event.action.skillcard;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.event.ship.DestroyRaptorEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.gain;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;

public class ScoutForFuelResultEventProcessor extends EventProcessor<ScoutForFuelResultEvent> {

    private static final int LOWEST_ROLL_FOR_FUEL = 4;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.SCOUT_FOR_FUEL, result -> result >= LOWEST_ROLL_FOR_FUEL);

    @Override
    public Followup process() {
        return game.turn().dieRoll().result() >= LOWEST_ROLL_FOR_FUEL
                ? single(gain(FUEL, 1))
                : single(new DestroyRaptorEvent());
    }
}
