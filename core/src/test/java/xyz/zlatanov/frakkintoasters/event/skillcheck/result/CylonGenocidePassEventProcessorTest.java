package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

class CylonGenocidePassEventProcessorTest extends EventTestHarness<CylonGenocidePassEvent> {

    @Test
    void shouldDestroyAllCylonShipsOnMainGameBoard() {
        val raider = raiderAt(GALACTICA_SPACE_1);
        val heavyRaider = heavyRaiderAt(GALACTICA_SPACE_2);
        val basestar = basestarAt(GALACTICA_SPACE_3);

        execute(new CylonGenocidePassEvent());

        assertNoShips(GALACTICA_SPACE_1);
        assertNoShips(GALACTICA_SPACE_2);
        assertNoShips(GALACTICA_SPACE_3);
        assertTrue(cylonShips.raiders().contains(raider));
        assertTrue(cylonShips.heavyRaiders().contains(heavyRaider));
        assertTrue(cylonShips.basestars().contains(basestar));
    }

    @Test
    void shouldNotDestroyHumanShips() {
        val viper = viperAt(GALACTICA_SPACE_4);
        val civilianShip = civilianShipAt(GALACTICA_SPACE_4);
        raiderAt(GALACTICA_SPACE_4);

        execute(new CylonGenocidePassEvent());

        assertEquals(Set.of(viper, civilianShip), Set.copyOf(galacticaBoard.shipsIn(GALACTICA_SPACE_4)));
    }

    @Test
    void shouldNotDestroyShipsOnCylonFleetBoardOrCenturions() {
        raiderAt(CYLON_FLEET_SPACE_1);
        val centurion = centurion();
        galacticaBoard.boardGalactica(centurion);

        execute(new CylonGenocidePassEvent());

        assertShipCount(CYLON_FLEET_SPACE_1, 1);
        assertTrue(galacticaBoard.boardingPartyTrack().containsKey(centurion));
    }
}
