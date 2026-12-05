package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;

public class AttackOnTheColonyPassEventProcessor extends EventProcessor<AttackOnTheColonyPassEvent> {

    // Only the main board: the Cylon Fleet board keeps its basestars (the errata of rule A2.3.12).
    @Override
    public Followup process() {
        for (val basestar : galacticaBoard.shipsInSpace(Basestar.class)) {
            ops.ship(basestar.id()).destroy();
        }
        ops.galactica().removeFromGame(Basestar.class, 1);
        return Followup.NONE;
    }
}
