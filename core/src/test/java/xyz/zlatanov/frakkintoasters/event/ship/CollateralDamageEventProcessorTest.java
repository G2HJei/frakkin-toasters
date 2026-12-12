package xyz.zlatanov.frakkintoasters.event.ship;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;

class CollateralDamageEventProcessorTest extends EventTestHarness<CollateralDamageEvent> {

    List<Integer> raiders;

    @BeforeEach
    void setUp() {
        raiders = List.of(raiderAt(GALACTICA_SPACE_1).id(), raiderAt(GALACTICA_SPACE_1).id(), raiderAt(GALACTICA_SPACE_1).id());
        raiderAt(GALACTICA_SPACE_2);
    }

    @Test
    void destroysAsManyRaidersOfTheAreaAsHePicked() {
        execute(new CollateralDamageEvent(1, GALACTICA_SPACE_1, 2));

        assertEquals(List.of(Collections.max(raiders)), galacticaBoard.shipsIn(GALACTICA_SPACE_1, Raider.class).stream().map(Ship::id).toList());
        assertEquals(1, galacticaBoard.shipsIn(GALACTICA_SPACE_2, Raider.class).size());
    }

    @Test
    void noMoreThanTheAreaHolds() {
        assertInvalid(new CollateralDamageEvent(1, GALACTICA_SPACE_2, 2));
    }
}
