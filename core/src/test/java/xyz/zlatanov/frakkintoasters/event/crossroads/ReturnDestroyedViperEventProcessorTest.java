package xyz.zlatanov.frakkintoasters.event.crossroads;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReturnDestroyedViperEventProcessorTest extends EventTestHarness<ReturnDestroyedViperEvent> {

    private static final int VIPER          = 1;
    private static final int RAPTOR         = 11;
    private static final int ASSAULT_RAPTOR = 21;
    private static final int MARK_VII       = 71;

    @Test
    void aDestroyedViperComesBack() {
        destroy(VIPER);

        execute(new ReturnDestroyedViperEvent());

        assertTrue(inReserves(VIPER));
    }

    // "Assault raptors are treated as vipers, not raptors, for all game effects." (rule 11.3.2.2)
    @Test
    void aDestroyedAssaultRaptorCountsAsAViper() {
        destroy(ASSAULT_RAPTOR, RAPTOR);

        execute(new ReturnDestroyedViperEvent());

        assertTrue(inReserves(ASSAULT_RAPTOR));
        assertFalse(inReserves(RAPTOR));
    }

    @Test
    void theBestKindComesBackFirst() {
        ops.ship(MARK_VII).repair();
        destroy(VIPER, ASSAULT_RAPTOR, MARK_VII);

        execute(new ReturnDestroyedViperEvent());

        assertTrue(inReserves(MARK_VII));
        assertFalse(inReserves(ASSAULT_RAPTOR));
        assertFalse(inReserves(VIPER));
    }

    // The assault raptors next to the board since the start of the game aren't destroyed vipers (rule 11.3.2.2).
    @Test
    void nothingComesBackWhenNoneIsDestroyed() {
        int before = galacticaBoard.reserves().size();

        execute(new ReturnDestroyedViperEvent());

        assertEquals(before, galacticaBoard.reserves().size());
    }

    private void destroy(int... ships) {
        Arrays.stream(ships).forEach(ship -> ops.ship(ship).destroy());
    }

    private boolean inReserves(int id) {
        return galacticaBoard.reserves().stream().map(Ship::id).anyMatch(ship -> ship == id);
    }
}
