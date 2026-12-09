package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterSkillCheckPassed;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterStrengthTotaled;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeSkillCheckMade;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor.canPlay;
import static xyz.zlatanov.frakkintoasters.state.RollKind.RAIDER_ATTACK;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CHANGE_OF_PLANS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.POLITICAL_PROWESS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.POWER_FAILURE;

class PlayInterruptCardEventProcessorTest extends EventTestHarness<PlayInterruptCardEvent> {

    SkillCard strategicPlanning = new SkillCard(3, STRATEGIC_PLANNING);
    SkillCard calculations      = new SkillCard(3, CALCULATIONS);

    @BeforeEach
    void setUpWindow() {
        player(1).character(WILLIAM_ADAMA);
        player(2).character(LAURA_ROSLIN);
        player(2).skillCards().addOnTop(strategicPlanning, calculations);
        ops.interrupts().openWindow(new BeforeDieRoll());
    }

    @Test
    void shouldPlayTheCardFaceDownIntoTheWindow() {
        execute(PlayInterruptCardEvent.play(2, strategicPlanning));

        assertEquals(List.of(new PlayedInterruptCard(2, strategicPlanning, null)), game.turn().windowCards());
        assertSkillCards(2, calculations);
    }

    @Test
    void shouldPass() {
        execute(PlayInterruptCardEvent.pass(2));

        assertEquals(List.of(), game.turn().windowCards());
        assertSkillCards(2, strategicPlanning, calculations);
    }

    @Test
    void shouldPlayACardTheWindowTakes() {
        assertInvalid(new PlayInterruptCardEvent(2, calculations, 1));
    }

    // Each card of a skill check in its own window, while it changes the check: "Political Prowess" before a location's
    // check is made, "Declare Emergency" when the check then passes, "Change of Plans" on a pass.
    @Test
    void shouldPlayTheCardsOfASkillCheckWhileTheyChangeIt() {
        val roslin = game.player(2);
        game.startSkillCheck(ADMIRALS_QUARTERS);
        assertTrue(canPlay(game, roslin, POLITICAL_PROWESS, new BeforeSkillCheckMade()));
        assertFalse(canPlay(game, roslin, POLITICAL_PROWESS, new BeforeDieRoll()));
        game.startSkillCheck(POWER_FAILURE);
        assertFalse(canPlay(game, roslin, POLITICAL_PROWESS, new BeforeSkillCheckMade()));

        game.startSkillCheck(ADMIRALS_QUARTERS).totalStrength(5);
        assertTrue(canPlay(game, roslin, DECLARE_EMERGENCY, new AfterStrengthTotaled()));
        game.startSkillCheck(ADMIRALS_QUARTERS).totalStrength(4); // 2 less than 7 still fails
        assertFalse(canPlay(game, roslin, DECLARE_EMERGENCY, new AfterStrengthTotaled()));

        game.activeSkillCheck().result(PASS);
        assertTrue(canPlay(game, roslin, CHANGE_OF_PLANS, new AfterSkillCheckPassed()));
        game.activeSkillCheck().replacePassResult();
        assertFalse(canPlay(game, roslin, CHANGE_OF_PLANS, new AfterSkillCheckPassed()));
        assertInvalid(PlayInterruptCardEvent.play(2, new SkillCard(6, POLITICAL_PROWESS)));
    }

    @Test
    void shouldPlayACardFromTheHand() {
        assertInvalid(PlayInterruptCardEvent.play(1, strategicPlanning));
    }

    @Test
    void shouldNotPlayAsARevealedCylon() {
        player(1).skillCards().addOnTop(strategicPlanning);
        revealCylon();

        assertInvalid(PlayInterruptCardEvent.play(1, strategicPlanning));
    }

    @Test
    void shouldPlayOnlyIntoAnOpenWindow() {
        ops.interrupts().closeWindow();

        assertInvalid(PlayInterruptCardEvent.pass(2));
    }

    @Test
    void shouldAddOrSubtract1WithCalculations() {
        reopen();

        execute(new PlayInterruptCardEvent(2, calculations, -1));

        assertEquals(List.of(new PlayedInterruptCard(2, calculations, -1)), game.turn().windowCards());
    }

    // A raider's attack on Galactica hits on 8: +1 or -1 changes what a 7 or an 8 does, not a 3.
    @Test
    void shouldPlayCalculationsOnlyWhenItChangesWhatTheRollDoes() {
        rollForRaiderAttack(3);
        assertInvalid(new PlayInterruptCardEvent(2, calculations, 1));

        rollForRaiderAttack(7);
        assertTrue(canPlay(game, game.player(2), CALCULATIONS, new AfterDieRoll()));
        rollForRaiderAttack(8);
        assertTrue(canPlay(game, game.player(2), CALCULATIONS, new AfterDieRoll()));
    }

    @Test
    void shouldNameWhatCalculationsAdds() {
        reopen();

        assertInvalid(PlayInterruptCardEvent.play(2, calculations));
    }

    @Test
    void shouldAddOrSubtractOnly1WithCalculations() {
        reopen();

        assertInvalid(new PlayInterruptCardEvent(2, calculations, 2));
    }

    @Test
    void shouldNameAModifierOnlyForCalculations() {
        assertInvalid(new PlayInterruptCardEvent(2, strategicPlanning, 1));
    }

    @Test
    void shouldNameNoModifierToPass() {
        assertInvalid(new PlayInterruptCardEvent(2, null, 1));
    }

    private void rollForRaiderAttack(int value) {
        ops.interrupts().closeWindow();
        ops.startDieRoll(new RollFor(RAIDER_ATTACK, List.of(8)));
        nextRoll(value);
        ops.rollDie();
        ops.interrupts().openWindow(new AfterDieRoll());
    }

    private void reopen() {
        ops.interrupts().closeWindow();
        rolled(4);
        ops.interrupts().openWindow(new AfterDieRoll());
    }
}
