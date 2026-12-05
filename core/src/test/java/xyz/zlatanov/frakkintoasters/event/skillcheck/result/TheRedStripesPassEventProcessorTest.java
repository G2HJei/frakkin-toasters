package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;

class TheRedStripesPassEventProcessorTest extends EventTestHarness<TheRedStripesPassEvent> {

    // The heavy raiders and centurions on the main board go back to the supply, then 2 of each leave the game.
    @Test
    void theHeavyRaidersAndCenturionsLeaveTheBoardAndTwoOfEachTheGame() {
        ops.galactica().placeHeavyRaider(GALACTICA_SPACE_3);
        ops.galactica().placeCenturion();
        int heavyRaiders = game.cylonShips().available(HEAVY_RAIDER);
        int centurions = game.cylonShips().availableCenturions();

        execute(new TheRedStripesPassEvent());

        assertTrue(galacticaBoard.shipsInSpace(HeavyRaider.class).isEmpty());
        assertTrue(galacticaBoard.boardingPartyTrack().isEmpty());
        assertEquals(heavyRaiders + 1 - 2, game.cylonShips().available(HEAVY_RAIDER));
        assertEquals(centurions + 1 - 2, game.cylonShips().availableCenturions());
    }
}
