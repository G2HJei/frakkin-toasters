package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.BRENDAN_HOTDOG_COSTANZA;

// "the ships are activated one entire space area at a time in the order of the current player's choice" (rule 11.5),
// asked only when the order can change what a raider does. Clockwise, the areas are 3, 1, 2, 4, 7-8, 5-6.
class ActivateRaiderAreasEventProcessorTest extends EventTestHarness<ActivateRaiderAreasEvent> {

    // The raider at 1 may destroy the last civilian ship, and the one at 4 then attacks Galactica instead of moving
    // toward it.
    @Test
    void theCurrentPlayerChoosesWhenTheLastCivilianShipOfAnAreaMayGo() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(one(
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders),
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_4, raiders)));
    }

    // No raider reaches the civilian ship at 7-8 this activation: both move toward it, whichever goes first.
    @Test
    void theFirstAreaClockwiseGoesWhenNoRaiderCanDestroyACivilianShip() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        civilianShipAt(GALACTICA_SPACE_7_8);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders));
    }

    @Test
    void aViperKeepsTheCivilianShipOfItsArea() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        viperAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders));
    }

    // The second raider at 1 finds no viper once the first has damaged or destroyed it.
    @Test
    void aRaiderPastTheVipersMayDestroyTheCivilianShip() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_1);
        viperAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val raider3 = raiderAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id(), raider3.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(one(
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders),
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_4, raiders)));
    }

    @Test
    void aCivilianShipLeftInTheAreaChangesNothing() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders));
    }

    // The raider at 4 moves toward the nearer civilian ship at 7-8 whether the one at 1 is left or not.
    @Test
    void theRaidersMoveTheSameWayEitherWay() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_7_8);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders));
    }

    // With the civilian ships at 3, 2 and 7-8 the raider at 1 moves clockwise to 2, as it does with the one at 7-8
    // alone; but with 3 and 7-8 it moves to 3.
    @Test
    void everySetOfEmptiedAreasCounts() {
        val raider1 = raiderAt(GALACTICA_SPACE_3);
        civilianShipAt(GALACTICA_SPACE_3);
        val raider2 = raiderAt(GALACTICA_SPACE_1);
        val raider3 = raiderAt(GALACTICA_SPACE_2);
        civilianShipAt(GALACTICA_SPACE_2);
        civilianShipAt(GALACTICA_SPACE_7_8);
        val raiders = List.of(raider1.id(), raider2.id(), raider3.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(one(
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_3, raiders),
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders),
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_2, raiders)));
    }

    // "Escort" may destroy the viper at 4 instead of the civilian ship at 1, and the raider at 4 then finds none.
    @Test
    void escortMayFreeTheRaidersOfAnotherArea() {
        player(1).character(BRENDAN_HOTDOG_COSTANZA);
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        viperAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(one(
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders),
                new ActivateRaiderAreaEvent(GALACTICA_SPACE_4, raiders)));
    }

    @Test
    void withoutEscortAViperElsewhereStaysPut() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_4);
        viperAt(GALACTICA_SPACE_4);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders));
    }

    // With one area there is nothing to choose.
    @Test
    void oneSpaceAreaActivatesAtOnce() {
        val raider1 = raiderAt(GALACTICA_SPACE_1);
        val raider2 = raiderAt(GALACTICA_SPACE_1);
        val raiders = List.of(raider1.id(), raider2.id());

        execute(new ActivateRaiderAreasEvent(raiders));

        assertFollowup(new ActivateRaiderAreaEvent(GALACTICA_SPACE_1, raiders));
    }

    // A raider destroyed in the meantime doesn't activate.
    @Test
    void nothingIsLeftOnceTheRaidersAreGone() {
        execute(new ActivateRaiderAreasEvent(List.of(99)));
    }
}
