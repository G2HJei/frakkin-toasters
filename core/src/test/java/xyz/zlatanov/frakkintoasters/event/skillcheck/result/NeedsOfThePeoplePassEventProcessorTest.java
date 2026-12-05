package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ARMORY;
import static xyz.zlatanov.frakkintoasters.state.board.Location.COMMAND;

class NeedsOfThePeoplePassEventProcessorTest extends EventTestHarness<NeedsOfThePeoplePassEvent> {

    @Test
    void theChosenDamagedLocationIsRepaired() {
        ops.sandbox().damage(COMMAND);
        assertTrue(NeedsOfThePeoplePassEventProcessor.canRepair(game));

        execute(new NeedsOfThePeoplePassEvent(1, COMMAND));

        assertFalse(galacticaBoard.isDamaged(COMMAND));
        assertFalse(NeedsOfThePeoplePassEventProcessor.canRepair(game));
    }

    @Test
    void notALocationThatIsntDamaged() {
        ops.sandbox().damage(COMMAND);

        assertInvalid(new NeedsOfThePeoplePassEvent(1, ARMORY));
    }
}
