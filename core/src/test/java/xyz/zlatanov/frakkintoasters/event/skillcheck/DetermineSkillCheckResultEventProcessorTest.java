package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterSkillCheckPassed;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.InstallUpgradesEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.IronWillEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PARTIAL_PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ELECTIONS_LOOM;
import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESEARCH_LAB;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.FAIL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.AIRLOCK;

class DetermineSkillCheckResultEventProcessorTest extends EventTestHarness<DetermineSkillCheckResultEvent> {

    private SkillCheck skillCheck;

    @BeforeEach
    void setUp() {
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS); // difficulty 7
    }

    @Test
    void shouldPassWhenStrengthEqualsDifficulty() {
        skillCheck.totalStrength(7);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PASS, skillCheck.result());
        assertFollowup(all(changeOfPlans(), resolve(), end()));
    }

    @Test
    void shouldFailWhenStrengthIsBelowDifficulty() {
        skillCheck.totalStrength(6);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertFalse(skillCheck.failResultPrevented());
        assertFollowup(all(resolve(), end()));
    }

    @Test
    void shouldReduceDifficultyBy2WhenEmergencyIsDeclared() {
        skillCheck.declareEmergency();
        skillCheck.totalStrength(5);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PASS, skillCheck.result());
        assertFollowup(all(changeOfPlans(), resolve(), end()));
    }

    @Test
    void shouldReduceDifficultyBy4WithJuryRigged() {
        skillCheck.playedBefore(1, List.of(new SkillCard(1, JURY_RIGGED)));
        skillCheck.totalStrength(3);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PASS, skillCheck.result());
        assertFollowup(all(changeOfPlans(), resolve(), end()));
    }

    @Test
    void shouldCombineDifficultyReductions() {
        skillCheck.playedBefore(1, List.of(new SkillCard(1, JURY_RIGGED)));
        skillCheck.declareEmergency();
        skillCheck.totalStrength(1);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PASS, skillCheck.result());
        assertFollowup(all(changeOfPlans(), resolve(), end()));
    }

    @Test
    void shouldPreventFailResultWithIronWillWhenStrengthIsWithin4OfDifficulty() {
        skillCheck.resolved(IRON_WILL);
        skillCheck.totalStrength(3);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertTrue(skillCheck.failResultPrevented());
        assertFollowup(all(resolve(), end()));
    }

    @Test
    void shouldNotPreventFailResultWithIronWillWhenStrengthIsNotWithin4OfDifficulty() {
        skillCheck.resolved(IRON_WILL);
        skillCheck.totalStrength(2);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertFalse(skillCheck.failResultPrevented());
        assertFollowup(all(resolve(), end()));
    }

    @Test
    void shouldCompareIronWillWithReducedDifficulty() {
        skillCheck.resolved(IRON_WILL);
        skillCheck.declareEmergency();
        skillCheck.totalStrength(1);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertTrue(skillCheck.failResultPrevented());
        assertFollowup(all(resolve(), end()));
    }

    @Test
    void shouldLoseMoraleWithIronWillWhenStrengthIs0OrLess() {
        skillCheck.resolved(IRON_WILL);
        skillCheck.totalStrength(0);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertFalse(skillCheck.failResultPrevented());
        assertFollowup(all(new IronWillEvent(), new ResolveSkillCheckResultEvent(), new EndSkillCheckEvent()));
    }

    @Test
    void shouldDraw2EngineeringCardsWithInstallUpgradesWhenPassed() {
        skillCheck.resolved(INSTALL_UPGRADES);
        skillCheck.totalStrength(7);

        execute(new DetermineSkillCheckResultEvent());

        assertFollowup(all(single(new InstallUpgradesEvent(true)), changeOfPlans(),
                resolve(), end()));
    }

    @Test
    void shouldDraw1EngineeringCardWithInstallUpgradesWhenFailed() {
        skillCheck.resolved(INSTALL_UPGRADES);
        skillCheck.totalStrength(6);

        execute(new DetermineSkillCheckResultEvent());

        assertFollowup(all(new InstallUpgradesEvent(false), new ResolveSkillCheckResultEvent(), new EndSkillCheckEvent()));
    }

    @Test
    void shouldGainMiracleTokenWithASecondChanceWhenPassingPrintedDifficultyBy4() {
        skillCheck.playedBefore(1, List.of(new SkillCard(5, A_SECOND_CHANCE)));
        skillCheck.totalStrength(11);

        execute(new DetermineSkillCheckResultEvent());

        assertFollowup(all(changeOfPlans(), resolve(),
                single(new ASecondChanceEvent()), end()));
    }

    @Test
    void shouldCompareASecondChanceWithPrintedDifficulty() {
        skillCheck.playedBefore(1, List.of(new SkillCard(5, A_SECOND_CHANCE)));
        skillCheck.declareEmergency();
        skillCheck.totalStrength(9);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PASS, skillCheck.result());
        assertFollowup(all(changeOfPlans(), resolve(), end()));
    }

    // Airlock: "Reduce the difficulty of this check by 4 if the character is in the "Brig.""
    @Test
    void shouldReduceTheAirlockDifficultyBy4OnACharacterInTheBrig() {
        player(2).character(GAIUS_BALTAR);
        moveTo(BRIG, GAIUS_BALTAR);
        game.startSkillCheck(AIRLOCK).targetPlayerNumber(2).totalStrength(8);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PASS, game.activeSkillCheck().result());
        assertFollowup(all(changeOfPlans(), resolve(), end()));
    }

    @Test
    void shouldKeepTheAirlockDifficultyOnACharacterOutOfTheBrig() {
        player(2).character(GAIUS_BALTAR);
        moveTo(RESEARCH_LAB, GAIUS_BALTAR);
        game.startSkillCheck(AIRLOCK).targetPlayerNumber(2).totalStrength(11);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, game.activeSkillCheck().result());
        assertFollowup(all(resolve(), end()));
    }

    @Test
    void shouldNotAllowBeforeStrengthIsTotaled() {
        assertInvalid(new DetermineSkillCheckResultEvent());
    }

    @Test
    void shouldNotAllowWhenResultIsAlreadyDetermined() {
        skillCheck.totalStrength(7).result(PASS);
        assertInvalid(new DetermineSkillCheckResultEvent());
    }

    private static Followup changeOfPlans() {
        return single(new OpenInterruptWindowEvent(new AfterSkillCheckPassed()));
    }

    private static Followup resolve() {
        return single(new ResolveSkillCheckResultEvent());
    }

    private static Followup end() {
        return single(new EndSkillCheckEvent());
    }

    // "A "Declare Emergency" Skill Card does not decrease any partial pass number of a skill check" (rule A2.3.8.2).
    @Test
    void shouldNotReducePartialPassNumberWhenEmergencyIsDeclared() {
        skillCheck = game.startSkillCheck(ELECTIONS_LOOM); // difficulty 8, partial pass 5
        skillCheck.declareEmergency();
        skillCheck.totalStrength(4);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertFollowup(all(resolve(), end()));
    }

    // "The "Iron Will" Skill Card does not change whether or not a partial success result is resolved" (rule A2.3.8.5): a
    // strength within 4 that reaches it is still a partial pass, and one under it is a fail, which "Iron Will" prevents.
    @Test
    void shouldStillPassPartiallyWithIronWill() {
        skillCheck = game.startSkillCheck(ELECTIONS_LOOM);
        skillCheck.resolved(IRON_WILL);
        skillCheck.totalStrength(5);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(PARTIAL_PASS, skillCheck.result());
        assertFalse(skillCheck.failResultPrevented());
        assertFollowup(all(resolve(), end()));
    }

    @Test
    void shouldNotReducePartialPassNumberWithIronWill() {
        skillCheck = game.startSkillCheck(ELECTIONS_LOOM);
        skillCheck.resolved(IRON_WILL);
        skillCheck.totalStrength(4);

        execute(new DetermineSkillCheckResultEvent());

        assertEquals(FAIL, skillCheck.result());
        assertTrue(skillCheck.failResultPrevented());
        assertFollowup(all(resolve(), end()));
    }
}
