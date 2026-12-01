package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

class DestroyCylonShipsEventProcessorTest extends EventTestHarness<DestroyCylonShipsEvent> {

    @Test
    void shouldDestroyAllTheCylonShipsInTheArea() {
        raiderAt(GALACTICA_SPACE_2);
        heavyRaiderAt(GALACTICA_SPACE_2);
        basestarAt(GALACTICA_SPACE_2);

        execute(new DestroyCylonShipsEvent(GALACTICA_SPACE_2));

        assertNoShips(GALACTICA_SPACE_2);
    }

    @Test
    void shouldLeaveOtherShipsAndOtherAreasAlone() {
        val raider = raiderAt(GALACTICA_SPACE_4);
        val viper = viperAt(GALACTICA_SPACE_2);
        civilianShipAt(GALACTICA_SPACE_2);

        execute(new DestroyCylonShipsEvent(GALACTICA_SPACE_2));

        assertEquals(GALACTICA_SPACE_4, locate(raider));
        assertEquals(GALACTICA_SPACE_2, locate(viper));
        assertShipCount(GALACTICA_SPACE_2, 2);
    }

    @Test
    void shouldNotTakeNoArea() {
        assertInvalid(new DestroyCylonShipsEvent(null));
    }

    @Test
    void shouldNotTakeAnAreaOfTheCylonFleetBoard() {
        assertInvalid(new DestroyCylonShipsEvent(CYLON_FLEET_SPACE_1));
    }

    @Test
    void shouldNotTakeALocationThatIsNotAnArea() {
        assertInvalid(new DestroyCylonShipsEvent(COMMAND));
    }
}
