package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;

class AttackOnTheColonyPassEventProcessorTest extends EventTestHarness<AttackOnTheColonyPassEvent> {

    // The basestars on the main board go back to the supply, then one leaves the game.
    @Test
    void theBasestarsLeaveTheBoardAndOneTheGame() {
        ops.galactica().placeBasestar(GALACTICA_SPACE_3);
        ops.galactica().placeBasestar(GALACTICA_SPACE_1);
        int supply = game.cylonShips().available(BASESTAR);

        execute(new AttackOnTheColonyPassEvent());

        assertTrue(galacticaBoard.shipsInSpace(Basestar.class).isEmpty());
        assertEquals(supply + 2 - 1, game.cylonShips().available(BASESTAR));
    }

    // With none on the board, one still leaves the game from the supply.
    @Test
    void oneLeavesTheGameFromTheSupply() {
        int supply = game.cylonShips().available(BASESTAR);

        execute(new AttackOnTheColonyPassEvent());

        assertEquals(supply - 1, game.cylonShips().available(BASESTAR));
    }
}
