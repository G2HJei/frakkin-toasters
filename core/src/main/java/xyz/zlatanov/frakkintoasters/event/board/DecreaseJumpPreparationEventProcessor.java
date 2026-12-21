package xyz.zlatanov.frakkintoasters.event.board;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class DecreaseJumpPreparationEventProcessor extends EventProcessor<DecreaseJumpPreparationEvent> {

    @Override
    public Followup process() {
        if (!game.galacticaInOrbit()) { // the track isn't used once Galactica is back at New Caprica (rule 8.7.2)
            ops.galactica().decreaseJumpPreparation();
        }
        return Followup.NONE;
    }
}
