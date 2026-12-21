package xyz.zlatanov.frakkintoasters.event.board;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.placeCivilianShips;

public class AdvancePursuitTrackEventProcessor extends EventProcessor<AdvancePursuitTrackEvent> {
    @Override
    public Followup process() {
        if (game.galacticaAway()) {
            return Followup.NONE; // the Cylon Fleet board stands still (choices.md)
        }
        val pursuit = ops.cylonFleet().advancePursuit();
        // In orbit around New Caprica the CAG places no civilian ship for the marker (rule 14.5.4).
        val civilianShips = !game.galacticaInOrbit();
        switch (pursuit) {
            case ONE_CIVILIAN_SHIP:
                return civilianShips ? placeCivilianShips(game, 1) : Followup.NONE;
            case TWO_CIVILIAN_SHIPS:
                return civilianShips ? placeCivilianShips(game, 2) : Followup.NONE;
            case AUTO_ATTACK:
                transferAllShipsToMainBoard();
            default:
                return Followup.NONE;
        }
    }

    private void transferAllShipsToMainBoard() {
        ops.cylonFleet().resetPursuit();
        ops.cylonFleet().moveShipsToGalactica();
    }
}
