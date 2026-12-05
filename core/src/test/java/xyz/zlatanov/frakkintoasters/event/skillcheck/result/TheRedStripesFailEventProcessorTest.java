package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEventProcessor;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TheRedStripesFailEventProcessorTest extends EventTestHarness<TheRedStripesFailEvent> {

    @Test
    void aHeavyRaiderInFrontOfGalactica() {
        execute(new TheRedStripesFailEvent());

        assertEquals(1, galacticaBoard.shipsIn(PlaceShipsEventProcessor.IN_FRONT, HeavyRaider.class).size());
    }
}
