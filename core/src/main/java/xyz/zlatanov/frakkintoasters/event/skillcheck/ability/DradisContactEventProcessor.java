package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_7_8;

public class DradisContactEventProcessor extends EventProcessor<DradisContactEvent> {

    @Override
    public Followup process() {
        if (game.galacticaAway()) {
            return Followup.NONE; // rule 14.4
        }
        ops.galactica().placeRaider(GALACTICA_SPACE_7_8);
        ops.galactica().placeRaider(GALACTICA_SPACE_7_8);
        return Followup.NONE;
    }
}
