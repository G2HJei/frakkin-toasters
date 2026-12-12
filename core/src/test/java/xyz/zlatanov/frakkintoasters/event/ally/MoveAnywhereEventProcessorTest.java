package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.IONIAN_NEBULA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;

// An ally's move to any location, without a discard (Dr. Sherman Cottle's and Simon O'Neill's results).
class MoveAnywhereEventProcessorTest extends EventTestHarness<MoveAnywhereEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(4).objective(IONIAN_NEBULA).build());
        player(1).character(KARA_STARBUCK_THRACE);
    }

    @Test
    void heMovesThere() {
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);

        execute(new MoveAnywhereEvent(1, ARMORY));

        assertEquals(ARMORY, locate(KARA_STARBUCK_THRACE));
    }

    // As a move would, it lands the viper he pilots, which goes back to the "Reserves".
    @Test
    void aPilotLandsHisViper() {
        val viper = viperAt(GALACTICA_SPACE_1).pilot(KARA_STARBUCK_THRACE);

        execute(new MoveAnywhereEvent(1, ARMORY));

        assertEquals(ARMORY, locate(KARA_STARBUCK_THRACE));
        assertTrue(galacticaBoard.reserves().contains(viper));
        assertNull(viper.pilot());
    }
}
