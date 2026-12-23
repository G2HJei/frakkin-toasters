package xyz.zlatanov.frakkintoasters.event.crisis;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.GameStep;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReturnToCrisisStepEventProcessorTest extends EventTestHarness<ReturnToCrisisStepEvent> {

    @Test
    void shouldMakeTheTurnReturnAfterTheActivateCylonShipsStep() {
        ops.changeStep(GameStep.CRISIS);

        execute(new ReturnToCrisisStepEvent());

        assertTrue(game.turn().returnsToCrisisStep());
    }

    @Test
    void shouldDoNothingForACardOfTheActionStep() {
        ops.changeStep(GameStep.ACTION); // "Caprica"

        execute(new ReturnToCrisisStepEvent());

        assertFalse(game.turn().returnsToCrisisStep());
    }
}
