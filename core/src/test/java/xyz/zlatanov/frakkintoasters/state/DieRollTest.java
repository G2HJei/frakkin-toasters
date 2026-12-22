package xyz.zlatanov.frakkintoasters.state;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipOnCylonFleetBoardResultEventProcessor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static xyz.zlatanov.frakkintoasters.state.RollKind.CYLON_FLEET_PLACEMENT;
import static xyz.zlatanov.frakkintoasters.state.RollKind.OTHER;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class DieRollTest {

    // a raider's attack on a viper: 5-7 damage it, 8 destroys it
    private final DieRoll roll = new DieRoll(new RollFor(RAIDER_ATTACK, List.of(5, 8), null), 1);

    @Test
    void shouldCountTheStepsTheResultReached() {
        assertNull(roll.outcome());

        roll.roll(4);
        assertEquals(0, roll.outcome());
        assertEquals(1, roll.outcomeWith(1));

        roll.play(STRATEGIC_PLANNING, 2);
        assertEquals(1, roll.outcome());
        assertEquals(1, roll.outcomeWith(-1));
        assertEquals(2, roll.outcomeWith(2));
    }

    // rule 13.1: the result is 1 to 8 after every modifier
    @Test
    void shouldReadTheOutcomeOfTheResultAsClamped() {
        roll.roll(8);
        roll.play(STRATEGIC_PLANNING, 2);

        assertEquals(2, roll.outcome());
        assertEquals(2, roll.outcomeWith(1));
    }

    // "Best of the Best": the result is how many raiders are destroyed
    @Test
    void shouldHaveNoStepsWithBestOfTheBest() {
        roll.play(BEST_OF_THE_BEST, 0);
        roll.roll(3);

        assertNull(roll.steps());
        assertNull(roll.outcome());
        assertEquals(RAIDER_ATTACK, roll.kind());
    }

    @Test
    void shouldBeAnOtherRollWithoutALabel() {
        val unlabeled = new DieRoll(null, 1);
        unlabeled.roll(5);

        assertEquals(OTHER, unlabeled.kind());
        assertNull(unlabeled.outcome());
    }

    // the Cylon Fleet board's areas 1, 2, 3, 4, 5-6 and 7-8
    @Test
    void shouldReadTheStepsFromWhatEachResultDoes() {
        assertEquals(new RollFor(CYLON_FLEET_PLACEMENT, List.of(2, 3, 4, 5, 7), null), PlaceShipOnCylonFleetBoardResultEventProcessor.ROLL_FOR);
    }
}
