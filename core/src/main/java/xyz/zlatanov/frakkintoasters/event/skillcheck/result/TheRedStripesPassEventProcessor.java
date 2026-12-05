package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;

public class TheRedStripesPassEventProcessor extends EventProcessor<TheRedStripesPassEvent> {

    static final int REMOVED_FROM_GAME = 2;

    // Only the main board: the Cylon Fleet board keeps its heavy raiders (the errata of rule A2.3.12).
    @Override
    public Followup process() {
        for (val heavyRaider : galacticaBoard.shipsInSpace(HeavyRaider.class)) {
            ops.ship(heavyRaider.id()).destroy();
        }
        for (val centurion : galacticaBoard.boardingPartyTrack().keySet()) {
            ops.galactica().destroyCenturion(centurion.id());
        }
        ops.galactica().removeFromGame(HeavyRaider.class, REMOVED_FROM_GAME);
        ops.galactica().removeCenturionsFromGame(REMOVED_FROM_GAME);
        return Followup.NONE;
    }
}
