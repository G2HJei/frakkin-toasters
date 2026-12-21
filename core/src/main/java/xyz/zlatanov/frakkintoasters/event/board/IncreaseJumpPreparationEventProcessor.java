package xyz.zlatanov.frakkintoasters.event.board;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.track.JumpPreparation.MINUS_1;

public class IncreaseJumpPreparationEventProcessor extends EventProcessor<IncreaseJumpPreparationEvent> {

    @Override
    public Followup process() {
        if (game.galacticaInOrbit()) {
            return NONE; // the track isn't used once Galactica is back at New Caprica (rule 8.7.2)
        }
        // "Auto Jump" comes after MINUS_1, and the fleet jumps when the token gets there (rule 12.1). The track has no
        // space for it: the token goes back to the start, as the jump would move it anyway.
        val autoJump = galacticaBoard.jumpPreparation() == MINUS_1;
        ops.galactica().increaseJumpPreparation();
        if (!autoJump) {
            return NONE;
        }
        // away from New Caprica, Galactica jumps back into its orbit instead (rule 14.5)
        return single(game.galacticaAway() ? new GalacticaReturnsEvent() : new JumpingTheFleetEvent());
    }
}
