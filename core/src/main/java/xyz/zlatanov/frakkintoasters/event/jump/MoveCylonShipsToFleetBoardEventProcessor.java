package xyz.zlatanov.frakkintoasters.event.jump;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class MoveCylonShipsToFleetBoardEventProcessor extends EventProcessor<MoveCylonShipsToFleetBoardEvent> {

    @Override
    public Followup process() {
        if (game.galacticaAway()) {
            return Followup.NONE; // rule 14.4
        }
        ops.cylonFleet().moveShipsFromGalactica();
        return Followup.NONE;
    }
}
