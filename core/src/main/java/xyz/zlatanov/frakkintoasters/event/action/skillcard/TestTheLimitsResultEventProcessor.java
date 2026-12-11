package xyz.zlatanov.frakkintoasters.event.action.skillcard;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.damageGalactica;

public class TestTheLimitsResultEventProcessor extends EventProcessor<TestTheLimitsResultEvent> {

    private static final int HIGHEST_ROLL_TO_DAMAGE = 5;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.TEST_THE_LIMITS, result -> result <= HIGHEST_ROLL_TO_DAMAGE);

    @Override
    public Followup process() {
        return game.turn().dieRoll().result() <= HIGHEST_ROLL_TO_DAMAGE ? damageGalactica() : NONE;
    }
}
