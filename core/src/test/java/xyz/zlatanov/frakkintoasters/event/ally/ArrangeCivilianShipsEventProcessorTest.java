package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.MoveCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;

// Anastasia "Dee" Dualla's upper result: every civilian ship looked at, then each moved at most once.
class ArrangeCivilianShipsEventProcessorTest extends EventTestHarness<ArrangeCivilianShipsEvent> {

    @Test
    void sheLooksAtEveryShipAndMovesEachToAnAdjacentArea() {
        player(1).character(KARA_STARBUCK_THRACE);
        val first = civilianShipAt(GALACTICA_SPACE_1);
        val second = civilianShipAt(GALACTICA_SPACE_4);

        execute(new ArrangeCivilianShipsEvent(1, List.of()));

        assertTrue(player(1).revealedCivilianShipIds().containsAll(List.of(first.id(), second.id())));
        val options = new ArrayList<Followup>(List.of(single(new NoOpEvent(1))));
        GALACTICA_SPACE_1.adjacentLocations().forEach(to -> options.add(all(new MoveCivilianShipEvent(first.id(), to),
                new ArrangeCivilianShipsEvent(1, List.of(first.id())))));
        GALACTICA_SPACE_4.adjacentLocations().forEach(to -> options.add(all(new MoveCivilianShipEvent(second.id(), to),
                new ArrangeCivilianShipsEvent(1, List.of(second.id())))));
        assertFollowup(one(options.toArray(Followup[]::new)));
    }

    @Test
    void aMovedShipMovesNoMore() {
        player(1).character(KARA_STARBUCK_THRACE);
        val ship = civilianShipAt(GALACTICA_SPACE_1);

        execute(new ArrangeCivilianShipsEvent(1, List.of(ship.id())));

        assertFollowup(NONE);
    }
}
