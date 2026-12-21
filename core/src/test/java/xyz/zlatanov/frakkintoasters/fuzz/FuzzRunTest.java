package xyz.zlatanov.frakkintoasters.fuzz;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.*;

class FuzzRunTest {

    // "all" plays the four by turns from seed 1, so a seed always plays the same objective.
    @Test
    void allPlaysTheFourByTurns() {
        assertEquals(List.of(KOBOL, EARTH, IONIAN_NEBULA, NEW_CAPRICA, KOBOL, EARTH, IONIAN_NEBULA, NEW_CAPRICA),
                LongStream.rangeClosed(1, 8).mapToObj(seed -> FuzzRun.objective("all", seed)).toList());
    }

    @Test
    void anObjectiveNamedPlaysEverySeed() {
        assertEquals(NEW_CAPRICA, FuzzRun.objective("new_caprica", 1));
        assertEquals(KOBOL, FuzzRun.Arguments.parse().objective(4));
        assertEquals(NEW_CAPRICA, FuzzRun.Arguments.parse("--objective", "NEW_CAPRICA").objective(1));
        assertThrows(IllegalArgumentException.class, () -> FuzzRun.Arguments.parse("--objective", "CAPRICA"));
    }
}
