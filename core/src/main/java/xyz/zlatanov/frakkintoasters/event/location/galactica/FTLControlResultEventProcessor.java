package xyz.zlatanov.frakkintoasters.event.location.galactica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class FTLControlResultEventProcessor extends EventProcessor<FTLControlResultEvent> {

    private static final int LOWEST_SAFE_ROLL = 7;

    public static final RollFor ROLL_FOR = RollFor.of(RollSource.FTL_CONTROL, FTLControlResultEventProcessor::safe);

    @Override
    public Followup process() {
        if (!safe(game.turn().dieRoll().result())) {
            val lostPopulation = galacticaBoard.jumpPreparation().lostPopulation();
            ops.galactica().decreasePopulation(lostPopulation);
        }
        return single(new JumpingTheFleetEvent());
    }

    private static boolean safe(int result) {
        return result >= LOWEST_SAFE_ROLL;
    }
}
