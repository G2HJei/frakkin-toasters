package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CHANGE_OF_PLANS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.IRON_WILL;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.JURY_RIGGED;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.PRISONER_REVOLT;

class DeclareEmergencyEventProcessorTest extends EventTestHarness<DeclareEmergencyEvent> {

    private static final SkillCard DECLARE_EMERGENCY_3 = new SkillCard(3, DECLARE_EMERGENCY);

    private SkillCheck skillCheck;

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        player(1).gainSkillCards(DECLARE_EMERGENCY_3);
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS).totalStrength(5);
    }

    @Test
    void shouldDeclareEmergency() {
        execute(new DeclareEmergencyEvent(1, DECLARE_EMERGENCY_3));

        assertNoSkillCards(1);
        assertEquals(List.of(DECLARE_EMERGENCY_3), leadershipDeck.discardedCards());
        assertTrue(skillCheck.emergencyDeclared());
    }

    @Test
    void shouldNotAllowBeforeStrengthIsTotaled() {
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS);
        assertInvalid(new DeclareEmergencyEvent(1, DECLARE_EMERGENCY_3));
    }

    @Test
    void shouldAllowOnlyOnePerSkillCheck() {
        skillCheck.declareEmergency();
        assertInvalid(new DeclareEmergencyEvent(1, DECLARE_EMERGENCY_3));
    }

    @Test
    void shouldNotAllowAfterResultIsDetermined() {
        skillCheck.result(PASS);
        assertInvalid(new DeclareEmergencyEvent(1, DECLARE_EMERGENCY_3));
    }

    @Test
    void shouldNotAllowCardNotInHand() {
        assertInvalid(new DeclareEmergencyEvent(2, DECLARE_EMERGENCY_3));
    }

    @Test
    void shouldNotAllowOtherCardType() {
        val changeOfPlans = new SkillCard(5, CHANGE_OF_PLANS);
        player(1).gainSkillCards(changeOfPlans);

        assertInvalid(new DeclareEmergencyEvent(1, changeOfPlans));
    }

    // Only when it changes the outcome: the "Admiral's Quarters" (7) then passes, and 7 already does.
    @ParameterizedTest
    @CsvSource({"4, false", "5, true", "6, true", "7, false"})
    void onlyWhenTheCheckThenPasses(int strength, boolean allowed) {
        restart(ADMIRALS_QUARTERS).totalStrength(strength);
        assertAllowed(allowed);
    }

    // "Jury Rigged" reduced it to 3 already.
    @ParameterizedTest
    @CsvSource({"0, false", "1, true", "2, true", "3, false"})
    void afterJuryRigged(int strength, boolean allowed) {
        restart(ADMIRALS_QUARTERS).playedBefore(2, List.of(new SkillCard(1, JURY_RIGGED))).totalStrength(strength);
        assertAllowed(allowed);
    }

    // "Iron Will" prevents the fail effect within 4 of the difficulty: 1 and 2 are within 4 of 5 but not of 7, 3 and 4
    // are of 7 already.
    @ParameterizedTest
    @CsvSource({"0, false", "1, true", "2, true", "3, false", "4, false", "5, true"})
    void whenIronWillThenPreventsTheFail(int strength, boolean allowed) {
        restart(ADMIRALS_QUARTERS).resolved(IRON_WILL).totalStrength(strength);
        assertAllowed(allowed);
    }

    // "Prisoner Revolt" (11, partial pass 6): 6 is a partial pass either way, and Iron Will prevents only a fail.
    @ParameterizedTest
    @CsvSource({"4, false", "5, true", "6, false", "8, false", "9, true"})
    void notForIronWillOnAPartialPass(int strength, boolean allowed) {
        restart(PRISONER_REVOLT).resolved(IRON_WILL).totalStrength(strength);
        assertAllowed(allowed);
    }

    private SkillCheck restart(SkillCheckType type) {
        game.endSkillCheck();
        return skillCheck = game.startSkillCheck(type);
    }

    private void assertAllowed(boolean allowed) {
        if (allowed) {
            execute(new DeclareEmergencyEvent(1, DECLARE_EMERGENCY_3));
            assertTrue(skillCheck.emergencyDeclared());
        } else {
            assertInvalid(new DeclareEmergencyEvent(1, DECLARE_EMERGENCY_3));
        }
    }

    // A client may send no card (F-ea9336): he plays none, the pass of a secret offer, and nothing changes.
    @Test
    void noCardDeclines() {
        execute(DeclareEmergencyEvent.decline(1));

        assertEquals(List.of(DECLARE_EMERGENCY_3), player(1).skillCards().cards());
        assertFalse(skillCheck.emergencyDeclared());
    }
}
