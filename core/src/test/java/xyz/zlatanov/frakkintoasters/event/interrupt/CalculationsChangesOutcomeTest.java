package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.state.DieRoll;
import xyz.zlatanov.frakkintoasters.state.RollFor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor.calculationsChangesOutcome;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;

class CalculationsChangesOutcomeTest {

    // a raider's attack on Galactica hits on 8: +1 or -1 matters on a 7 or an 8 only
    @ParameterizedTest
    @CsvSource({"1, false", "3, false", "6, false", "7, true", "8, true"})
    void shouldTellWhetherOneMoreOrLessChangesTheOutcome(int value, boolean changes) {
        val roll = new DieRoll(new RollFor(RAIDER_ATTACK, List.of(8), null), 1);
        roll.roll(value);

        assertEquals(changes, calculationsChangesOutcome(roll));
    }

    @Test
    void shouldNotTellBeforeTheRollOrWithoutSteps() {
        val labeled = new DieRoll(new RollFor(RAIDER_ATTACK, List.of(8), null), 1);
        assertNull(calculationsChangesOutcome(labeled));

        val other = new DieRoll(RollFor.OTHER, 1);
        other.roll(4);
        assertNull(calculationsChangesOutcome(other));
    }
}
