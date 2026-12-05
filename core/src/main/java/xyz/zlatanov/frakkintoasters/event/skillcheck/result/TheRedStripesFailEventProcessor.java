package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEventProcessor;

public class TheRedStripesFailEventProcessor extends EventProcessor<TheRedStripesFailEvent> {

    // From the Cylon Fleet board when the supply has none left (rule 11.4.2).
    @Override
    public Followup process() {
        ops.galactica().placeHeavyRaider(PlaceShipsEventProcessor.IN_FRONT);
        return Followup.NONE;
    }
}
