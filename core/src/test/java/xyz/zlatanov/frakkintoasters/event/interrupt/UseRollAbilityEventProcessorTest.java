package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforePilotedViperAttack;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.GameStep.ACTION;
import static xyz.zlatanov.frakkintoasters.state.GameStep.MOVEMENT;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;

class UseRollAbilityEventProcessorTest extends EventTestHarness<UseRollAbilityEvent> {

    SkillCard consolidatePower = new SkillCard(2, CONSOLIDATE_POWER);

    @Test
    void shouldPutTheAbilityIntoTheWindowInSecret() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        rolledThenOpen(new AfterDieRoll());

        execute(UseRollAbilityEvent.use(1, ECO_OFFICER));

        assertEquals(List.of(new UsedRollAbility(1, ECO_OFFICER, null, null)), game.turn().windowAbilities());
        assertEquals(List.of(), game.turn().dieRoll().abilities()); // it takes effect when the window closes
    }

    @Test
    void shouldAcceptAPass() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        rolledThenOpen(new AfterDieRoll());

        execute(UseRollAbilityEvent.pass(1));

        assertEquals(List.of(), game.turn().windowAbilities());
    }

    @Test
    void shouldPassWithoutACard() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        rolledThenOpen(new AfterDieRoll());

        assertInvalid(new UseRollAbilityEvent(1, null, consolidatePower, null));
    }

    @Test
    void shouldUseOnlyAnAbilityOfHisCharacter() {
        characters(KARL_HELO_AGATHON, KARL_HELO_AGATHON_ALT, WILLIAM_ADAMA);
        rolledThenOpen(new AfterDieRoll());

        assertInvalid(UseRollAbilityEvent.use(2, ECO_OFFICER));
    }

    @Test
    void shouldRerollWithEcoOfficerOnceATurn() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        rolledThenOpen(new AfterDieRoll());
        ops.player(1).useAbility(ECO_OFFICER);

        assertInvalid(UseRollAbilityEvent.use(1, ECO_OFFICER));
    }

    @Test
    void shouldNotRerollWithEcoOfficerOnAnotherPlayersTurn() {
        characters(WILLIAM_ADAMA, KARL_HELO_AGATHON, LAURA_ROSLIN);
        rolledThenOpen(new AfterDieRoll());

        assertInvalid(UseRollAbilityEvent.use(2, ECO_OFFICER));
    }

    @Test
    void shouldNotRerollBeforeTheRoll() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        startedThenOpen(new BeforeDieRoll());

        assertInvalid(UseRollAbilityEvent.use(1, ECO_OFFICER));
    }

    @Test
    void shouldNotRerollAFaceAnAbilitySet() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.replaceDieRoll(4, false);
        ops.interrupts().openWindow(new AfterDieRoll());

        assertInvalid(UseRollAbilityEvent.use(1, ECO_OFFICER));
    }

    @Test
    void shouldRerollWithFtlOperatorOnTheRollOfFtlControl() {
        characters(WILLIAM_ADAMA, FELIX_GAETA, LAURA_ROSLIN);
        rolledThenOpen(new AfterFtlControlRoll());

        execute(UseRollAbilityEvent.use(2, FTL_OPERATOR));

        assertEquals(List.of(new UsedRollAbility(2, FTL_OPERATOR, null, null)), game.turn().windowAbilities());
    }

    @Test
    void shouldNotRerollWithFtlOperatorAnotherRoll() {
        characters(WILLIAM_ADAMA, FELIX_GAETA, LAURA_ROSLIN);
        rolledThenOpen(new AfterDieRoll());

        assertInvalid(UseRollAbilityEvent.use(2, FTL_OPERATOR));
    }

    @Test
    void shouldRerollWithFtlOperatorOnceARoll() {
        characters(WILLIAM_ADAMA, FELIX_GAETA, LAURA_ROSLIN);
        rolledThenOpen(new AfterFtlControlRoll());
        ops.useAbilityOnDieRoll(FTL_OPERATOR);

        assertInvalid(UseRollAbilityEvent.use(2, FTL_OPERATOR));
    }

    @Test
    void shouldChooseTheResultWithLongshotOnHisTurn() {
        characters(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA);
        startedThenOpen(new BeforeDieRoll());

        execute(new UseRollAbilityEvent(1, LONGSHOT, null, 8));

        assertEquals(List.of(new UsedRollAbility(1, LONGSHOT, null, 8)), game.turn().windowAbilities());
    }

    @Test
    void shouldChooseAResultOfTheDie() {
        characters(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA);
        startedThenOpen(new BeforeDieRoll());

        assertInvalid(new UseRollAbilityEvent(1, LONGSHOT, null, 9));
    }

    @Test
    void shouldChooseAResult() {
        characters(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA);
        startedThenOpen(new BeforeDieRoll());

        assertInvalid(UseRollAbilityEvent.use(1, LONGSHOT));
    }

    @Test
    void shouldNotChooseTheResultOnAnotherPlayersTurn() {
        characters(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA);
        startedThenOpen(new BeforeDieRoll());
        game.turn().currentPlayerNumber(2);

        assertInvalid(new UseRollAbilityEvent(1, LONGSHOT, null, 5));
    }

    @Test
    void shouldNotChooseTheResultWithoutAMiracleToken() {
        characters(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA);
        startedThenOpen(new BeforeDieRoll());
        ops.player(1).loseMiracleTokens();

        assertInvalid(new UseRollAbilityEvent(1, LONGSHOT, null, 5));
    }

    @Test
    void shouldNameTheCardDiscardedForHotshotInHerActionStep() {
        katHoldsACardIn(ACTION);

        execute(new UseRollAbilityEvent(1, HOTSHOT, consolidatePower, null));

        assertEquals(List.of(new UsedRollAbility(1, HOTSHOT, consolidatePower, null)), game.turn().windowAbilities());
        assertEquals(List.of(consolidatePower), player(1).skillCards().cards()); // she discards it when the window closes
    }

    @Test
    void shouldDiscardACardForHotshot() {
        katHoldsACardIn(ACTION);

        assertInvalid(UseRollAbilityEvent.use(1, HOTSHOT));
    }

    @Test
    void shouldDiscardACardOfHerHandForHotshot() {
        katHoldsACardIn(ACTION);

        assertInvalid(new UseRollAbilityEvent(1, HOTSHOT, new SkillCard(5, CONSOLIDATE_POWER), null));
    }

    @Test
    void shouldNotUseHotshotOutOfHerActionStep() {
        katHoldsACardIn(MOVEMENT);

        assertInvalid(new UseRollAbilityEvent(1, HOTSHOT, consolidatePower, null));
    }

    @Test
    void shouldNotUseHotshotOnAnotherPlayersRollInHerActionStep() {
        katHoldsACardIn(ACTION);
        ops.startDieRoll(RollFor.OTHER, 2);

        assertInvalid(new UseRollAbilityEvent(1, HOTSHOT, consolidatePower, null));
    }

    // The current player rolls for the Cylon ships an "Executive Order" brings.
    @Test
    void shouldUseHotshotOnHerRollWhileAnotherPlayerActs() {
        katHoldsACardIn(ACTION);
        ops.actingPlayer(2);

        execute(new UseRollAbilityEvent(1, HOTSHOT, consolidatePower, null));

        assertEquals(List.of(new UsedRollAbility(1, HOTSHOT, consolidatePower, null)), game.turn().windowAbilities());
    }

    // Without the option "Wait for interrupt cards" the first card closes the window to the abilities too.
    @Test
    void shouldUseNoAbilityOnceACardWasPlayed() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        rolledThenOpen(new AfterDieRoll());
        val calculations = new SkillCard(1, CALCULATIONS);
        player(2).skillCards().addOnTop(calculations);
        ops.interrupts().play(new PlayedInterruptCard(2, calculations, 1));

        assertInvalid(UseRollAbilityEvent.use(1, ECO_OFFICER));
    }

    // Whoever plays "Best of the Best" rolls it, not the player who attacks. A game that waits for interrupt cards asks
    // her for both in one window.
    @Test
    void shouldUseHotshotWithTheBestOfTheBestShePlayedOnAnotherPlayersAttack() {
        setUpGame(Game.builder().options(GameOptions.builder().waitForInterrupts(true).build()).build());
        katHoldsACardOnAnotherPlayersAttack();
        val bestOfTheBest = new SkillCard(5, BEST_OF_THE_BEST);
        player(1).skillCards().addOnTop(bestOfTheBest);
        ops.interrupts().play(new PlayedInterruptCard(1, bestOfTheBest, null));

        execute(new UseRollAbilityEvent(1, HOTSHOT, consolidatePower, null));

        assertEquals(List.of(new UsedRollAbility(1, HOTSHOT, consolidatePower, null)), game.turn().windowAbilities());
    }

    @Test
    void shouldNotUseHotshotOnAnotherPlayersAttackWithoutBestOfTheBest() {
        katHoldsACardOnAnotherPlayersAttack();

        assertInvalid(new UseRollAbilityEvent(1, HOTSHOT, consolidatePower, null));
    }

    @Test
    void shouldNeedAnOpenWindow() {
        characters(KARL_HELO_AGATHON, LAURA_ROSLIN, WILLIAM_ADAMA);
        rolled(3);

        assertInvalid(UseRollAbilityEvent.pass(1));
    }

    private void characters(Character... characters) {
        for (int i = 0; i < characters.length; i++) {
            player(i + 1).character(characters[i]);
        }
    }

    private void rolledThenOpen(InterruptWindow window) {
        rolled(3);
        ops.interrupts().openWindow(window);
    }

    private void startedThenOpen(InterruptWindow window) {
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.interrupts().openWindow(window);
    }

    private void katHoldsACardOnAnotherPlayersAttack() {
        characters(LOUANNE_KAT_KATRAINE, LAURA_ROSLIN, WILLIAM_ADAMA);
        player(1).skillCards().addOnTop(consolidatePower);
        ops.changeStep(ACTION);
        ops.startDieRoll(RollFor.OTHER, 2);
        ops.interrupts().openWindow(new BeforePilotedViperAttack(RollFor.OTHER, 2));
    }

    private void katHoldsACardIn(GameStep step) {
        characters(LOUANNE_KAT_KATRAINE, LAURA_ROSLIN, WILLIAM_ADAMA);
        player(1).skillCards().addOnTop(consolidatePower);
        ops.changeStep(step);
        startedThenOpen(new BeforeDieRoll());
    }
}
