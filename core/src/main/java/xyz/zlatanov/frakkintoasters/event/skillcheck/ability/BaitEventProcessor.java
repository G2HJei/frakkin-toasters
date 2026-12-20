package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;

public class BaitEventProcessor extends EventProcessor<BaitEvent> {

    @Override
    public Followup process() {
        if (game.galacticaAway()) {
            return Followup.NONE; // rule 14.4.4
        }
        if (game.decks().civilianShipsLeft() > 0) {
            ops.galactica().placeCivilianShip(GALACTICA_SPACE_1);
        }
        return Followup.NONE;
    }
}
