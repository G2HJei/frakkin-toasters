package xyz.zlatanov.frakkintoasters.event;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

class MoveCivilianShipEventProcessorTest extends EventTestHarness<MoveCivilianShipEvent> {

    // "Communications": a civilian ship moves to an adjacent space area.
    @Test
    void aShipMovesToAnAdjacentArea() {
        CivilianShip ship = civilianShipAt(GALACTICA_SPACE_1);

        execute(new MoveCivilianShipEvent(ship.id(), GALACTICA_SPACE_2));

        assertEquals(GALACTICA_SPACE_2, locate(ship));
    }

    @Test
    void notFurther() {
        CivilianShip ship = civilianShipAt(GALACTICA_SPACE_1);

        assertInvalid(new MoveCivilianShipEvent(ship.id(), GALACTICA_SPACE_4));
    }

    @Test
    void onlyACivilianShipInSpace() {
        assertInvalid(new MoveCivilianShipEvent(999, GALACTICA_SPACE_2));
    }
}
