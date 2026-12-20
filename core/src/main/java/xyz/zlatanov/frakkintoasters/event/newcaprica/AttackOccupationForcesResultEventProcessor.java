package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

public class AttackOccupationForcesResultEventProcessor extends EventProcessor<AttackOccupationForcesResultEvent> {

    private static final int     LOWEST_ROLL_TO_DESTROY = 5;
    public static final  RollFor ROLL_FOR               = RollFor.of(RollSource.OCCUPATION_FORCES_ATTACK,
            result -> result >= LOWEST_ROLL_TO_DESTROY);

    @Override
    protected boolean isValid() {
        return game.turn().dieRoll() != null && event.location() != null
                && game.boards().newCaprica().occupationForces(event.location()) > 0;
    }

    @Override
    public Followup process() {
        if (game.turn().dieRoll().result() >= LOWEST_ROLL_TO_DESTROY) {
            ops.newCaprica().destroyOccupationForce(event.location());
        }
        return Followup.NONE;
    }
}
