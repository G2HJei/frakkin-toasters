package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterStrengthTotaled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.WATER_SABOTAGED;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.INSPIRATIONAL_LEADER;

class TotalSkillCheckStrengthEventProcessorTest extends EventTestHarness<TotalSkillCheckStrengthEvent> {

    private SkillCheck skillCheck;

    @BeforeEach
    void setUp() {
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS); // leadership and tactics
    }

    @Test
    void shouldSubtractNonMatchingFromMatchingStrength() {
        skillCheck.matchingPile().addOnTop(List.of(new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(4, LAUNCH_SCOUT)));
        skillCheck.nonMatchingPile().addOnTop(List.of(new SkillCard(2, CONSOLIDATE_POWER), new SkillCard(1, REPAIR)));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(4, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldAllowNegativeStrength() {
        skillCheck.matchingPile().addOnTop(new SkillCard(1, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(5, CONSOLIDATE_POWER));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(-4, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldCountEngineeringCardsAsPositiveWithScientificResearch() {
        skillCheck.playedBefore(1, List.of(new SkillCard(3, SCIENTIFIC_RESEARCH)));
        skillCheck.matchingPile().addOnTop(new SkillCard(2, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(List.of(new SkillCard(3, REPAIR), new SkillCard(1, CONSOLIDATE_POWER)));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(4, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldCountTreacheryCardsAsPositiveWithAtAnyCost() {
        skillCheck.playedBefore(1, List.of(new SkillCard(3, AT_ANY_COST)));
        skillCheck.matchingPile().addOnTop(new SkillCard(2, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(List.of(new SkillCard(5, EXPLOIT_A_WEAKNESS), new SkillCard(1, CONSOLIDATE_POWER)));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(6, skillCheck.totalStrength());
        assertFollowup(declareEmergencyThenDetermineResult());
    }

    @Test
    void shouldUseDoubledEngineeringStrengthWithEstablishNetwork() {
        skillCheck.resolved(ESTABLISH_NETWORK);
        skillCheck.matchingPile().addOnTop(new SkillCard(5, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(2, REPAIR));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(1, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldAddOnePerZeroStrengthCardWithAllHandsOnDeck() {
        skillCheck.resolved(ALL_HANDS_ON_DECK);
        skillCheck.matchingPile().addOnTop(List.of(
                new SkillCard(0, ALL_HANDS_ON_DECK), new SkillCard(0, QUICK_THINKING), new SkillCard(3, EXECUTIVE_ORDER)));
        skillCheck.nonMatchingPile().addOnTop(List.of(new SkillCard(0, BAIT), new SkillCard(2, CONSOLIDATE_POWER)));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(4, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldOpenTheWindowOfDeclareEmergencyBeforeDeterminingResult() {
        skillCheck.matchingPile().addOnTop(new SkillCard(5, EXECUTIVE_ORDER));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(5, skillCheck.totalStrength());
        assertFollowup(declareEmergencyThenDetermineResult());
    }

    // 2 less than 7 still fails: "Declare Emergency" can't change the outcome.
    @Test
    void noDeclareEmergencyWhenTheCheckStillFails() {
        skillCheck.matchingPile().addOnTop(new SkillCard(4, EXECUTIVE_ORDER));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(4, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    // "Jury Rigged" already took 4: 1 passes 7 - 4 - 2.
    @Test
    void declareEmergencyAfterJuryRigged() {
        skillCheck.playedBefore(1, List.of(new SkillCard(1, JURY_RIGGED)));
        skillCheck.matchingPile().addOnTop(new SkillCard(1, EXECUTIVE_ORDER));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(1, skillCheck.totalStrength());
        assertFollowup(declareEmergencyThenDetermineResult());
    }

    // "Iron Will": 1 is within 4 of 7 - 2 but not of 7, so "Declare Emergency" prevents the fail effect.
    @Test
    void declareEmergencyWhenIronWillThenPreventsTheFail() {
        skillCheck.resolved(IRON_WILL);
        skillCheck.matchingPile().addOnTop(new SkillCard(1, EXECUTIVE_ORDER));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(1, skillCheck.totalStrength());
        assertFollowup(declareEmergencyThenDetermineResult());
    }

    @Test
    void shouldOnlyDetermineResultWhenStrengthReachesPrintedDifficulty() {
        skillCheck.matchingPile().addOnTop(List.of(new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(4, LAUNCH_SCOUT)));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(7, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldNotAllowTotalingTwice() {
        skillCheck.totalStrength(3);
        assertInvalid(new TotalSkillCheckStrengthEvent());
    }

    @Test
    void shouldNotAllowWhenResultIsAlreadyDetermined() {
        skillCheck.result(PASS);
        assertInvalid(new TotalSkillCheckStrengthEvent());
    }

    private static Followup declareEmergencyThenDetermineResult() {
        return all(new OpenInterruptWindowEvent(new AfterStrengthTotaled()), new DetermineSkillCheckResultEvent());
    }

    // "Inspirational Leader": on the check of a Crisis Card William Adama drew, every 1 strength card counts positive.
    @Test
    void strengthOneCardsCountPositiveForWilliamAdama() {
        player(1).character(WILLIAM_ADAMA);
        game.endSkillCheck();
        skillCheck = game.startSkillCheck(WATER_SABOTAGED); // politics, leadership and tactics
        skillCheck.matchingPile().addOnTop(new SkillCard(3, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(List.of(new SkillCard(1, REPAIR), new SkillCard(2, REPAIR)));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(3 + 1 - 2, skillCheck.totalStrength());
        assertTrue(game.turn().hasUsed(1, INSPIRATIONAL_LEADER));
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    @Test
    void inspirationalLeaderIsNotUsedWithoutACardItTurns() {
        player(1).character(WILLIAM_ADAMA);
        game.endSkillCheck();
        skillCheck = game.startSkillCheck(WATER_SABOTAGED); // politics, leadership and tactics
        skillCheck.matchingPile().addOnTop(new SkillCard(1, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(2, REPAIR));

        execute(new TotalSkillCheckStrengthEvent());

        assertFalse(game.turn().hasUsed(1, INSPIRATIONAL_LEADER));
        assertFollowup(new DetermineSkillCheckResultEvent());
    }

    // Not on a location's check.
    @Test
    void notOnALocationsCheck() {
        player(1).character(WILLIAM_ADAMA);
        skillCheck.matchingPile().addOnTop(new SkillCard(3, EXECUTIVE_ORDER));
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(1, REPAIR));

        execute(new TotalSkillCheckStrengthEvent());

        assertEquals(2, skillCheck.totalStrength());
        assertFollowup(new DetermineSkillCheckResultEvent());
    }
}
