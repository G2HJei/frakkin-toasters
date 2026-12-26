package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.*;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.GameStep.ACTION;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_4;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class OpenInterruptWindowEventProcessorTest extends EventTestHarness<OpenInterruptWindowEvent> {

    SkillCard strategicPlanning = new SkillCard(3, STRATEGIC_PLANNING);
    SkillCard calculations      = new SkillCard(3, CALCULATIONS);
    SkillCard runInterference   = new SkillCard(3, RUN_INTERFERENCE);
    SkillCard majorVictory      = new SkillCard(1, MAJOR_VICTORY);

    @BeforeEach
    void setUpCharacters() {
        player(1).character(WILLIAM_ADAMA);
        player(2).character(LAURA_ROSLIN);
        player(3).character(KARA_STARBUCK_THRACE);
    }

    @Test
    void shouldNotPauseWithoutHolders() {
        player(1).skillCards().addOnTop(calculations); // for another window

        execute(new OpenInterruptWindowEvent(new BeforeDieRoll()));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
        assertNull(game.turn().dieRoll().value()); // the roll it comes before has started
    }

    // "Longshot": the result Anders chose isn't modified or rerolled, so no window opens after it.
    @Test
    void shouldNotOpenAfterAFixedResult() {
        player(2).skillCards().addOnTop(calculations);
        ops.startDieRoll(RollFor.OTHER, 1);
        ops.replaceDieRoll(5, true);

        execute(new OpenInterruptWindowEvent(new AfterDieRoll()));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldAskTheHoldersAtOnceClockwiseFromTheCurrentPlayer() {
        game.turn().currentPlayerNumber(2);
        player(1).skillCards().addOnTop(strategicPlanning);
        player(3).skillCards().addOnTop(strategicPlanning);

        execute(new OpenInterruptWindowEvent(new BeforeDieRoll()));

        assertFollowup(all(
                single(new SimultaneousDecisionsEvent(List.of(
                        new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class),
                        new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class)))),
                single(new CloseInterruptWindowEvent(true))));
        assertEquals(Optional.of(new BeforeDieRoll()), game.turn().interruptWindow());
    }

    @Test
    void shouldNotAskARevealedCylon() {
        revealCylon();
        player(1).skillCards().addOnTop(strategicPlanning);

        execute(new OpenInterruptWindowEvent(new BeforeDieRoll()));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldNotStartADieRollAfterIt() {
        rolled(5);
        val roll = game.turn().dieRoll();

        execute(new OpenInterruptWindowEvent(new AfterDieRoll()));

        assertSame(roll, game.turn().dieRoll());
    }

    @Test
    void shouldAskForCalculationsOncePerDieRoll() {
        rolled(5);
        player(2).skillCards().addOnTop(calculations);
        ops.playOnDieRoll(CALCULATIONS, 1); // played in the window before a reroll

        execute(new OpenInterruptWindowEvent(new AfterViperAttacked(1)));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldAskForRunInterferenceOnlyAPilotWithRaidersInHisSpaceArea() {
        player(3).skillCards().addOnTop(runInterference);
        player(2).skillCards().addOnTop(runInterference);
        ops.player(3).pilot(viperAt(GALACTICA_SPACE_2).id());
        raiderAt(GALACTICA_SPACE_2);
        raiderAt(GALACTICA_SPACE_4);

        execute(new OpenInterruptWindowEvent(new BeforeRaidersActivate()));

        assertFollowup(all(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent()));
    }

    @Test
    void shouldNotAskForRunInterferenceWithoutRaidersInThePilotsSpaceArea() {
        player(3).skillCards().addOnTop(runInterference);
        ops.player(3).pilot(viperAt(GALACTICA_SPACE_2).id());
        raiderAt(GALACTICA_SPACE_4);

        execute(new OpenInterruptWindowEvent(new BeforeRaidersActivate()));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldAskForMajorVictoryOnlyThePlayerWhoDestroyedTheShip() {
        player(1).skillCards().addOnTop(majorVictory);
        player(2).skillCards().addOnTop(majorVictory);
        ops.actingPlayer(2);

        execute(new OpenInterruptWindowEvent(new AfterBasestarOrCenturionDestroyed()));

        assertFollowup(all(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent()));
    }

    @Test
    void shouldAskForMajorVictoryOnceATurn() {
        player(1).skillCards().addOnTop(majorVictory, majorVictory);
        val played = new PlayedInterruptCard(1, majorVictory, null);
        ops.interrupts().openWindow(new AfterBasestarOrCenturionDestroyed());
        ops.interrupts().play(played);
        ops.interrupts().resolve(played);
        ops.interrupts().closeWindow();

        execute(new OpenInterruptWindowEvent(new AfterBasestarOrCenturionDestroyed()));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
        assertEquals(List.of(MAJOR_VICTORY), game.turn().resolvedInterruptCardTypes());
    }

    // "Best of the Best" makes its player roll, so Kat is asked for a "Hotshot" after her cards on another's attack.
    @Test
    void shouldAskForHotshotWithBestOfTheBestOnAnotherPlayersAttack() {
        waitForInterrupts();
        katsActionStep();
        player(1).skillCards().addOnTop(new SkillCard(5, BEST_OF_THE_BEST), calculations);

        execute(new OpenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 2)));

        assertFollowup(all(all(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class), new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)),
                single(new CloseInterruptWindowEvent())));
    }

    @Test
    void shouldNotAskForHotshotWithoutACardBesidesBestOfTheBest() {
        waitForInterrupts();
        katsActionStep();
        player(1).skillCards().addOnTop(new SkillCard(5, BEST_OF_THE_BEST));

        execute(new OpenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 2)));

        assertFollowup(all(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent()));
    }

    // A game that doesn't wait for interrupt cards asks for the abilities once the cards have resolved.
    @Test
    void shouldAskForTheCardsAloneBeforeTheAbilities() {
        katsActionStep();
        player(1).skillCards().addOnTop(strategicPlanning);

        execute(new OpenInterruptWindowEvent(new BeforeDieRoll(RollFor.OTHER, 1)));

        assertFollowup(all(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class), new CloseInterruptWindowEvent(true)));
    }

    @Test
    void shouldAskForTheAbilitiesRightAwayWithoutACard() {
        katsActionStep();
        player(1).skillCards().addOnTop(calculations); // for "Hotshot" to discard

        execute(new OpenInterruptWindowEvent(new BeforeDieRoll(RollFor.OTHER, 1)));

        assertFollowup(new OpenRollAbilityWindowEvent(new BeforeDieRoll(RollFor.OTHER, 1)));
        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldNotAskForHotshotOnAnotherPlayersRoll() {
        katsActionStep();
        player(1).skillCards().addOnTop(new SkillCard(5, BEST_OF_THE_BEST), calculations);

        execute(new OpenInterruptWindowEvent(new BeforeDieRoll(RollFor.OTHER, 2)));

        assertEquals(Optional.empty(), game.turn().interruptWindow());
    }

    @Test
    void shouldNotOpenAWindowWhileOneIsOpen() {
        ops.interrupts().openWindow(new BeforeDieRoll());

        assertInvalid(new OpenInterruptWindowEvent(new AfterDieRoll()));
    }

    private void waitForInterrupts() {
        setUpGame(Game.builder().options(GameOptions.builder().waitForInterrupts(true).build()).build());
        setUpCharacters();
    }

    private void katsActionStep() {
        ops.player(1).removeCharacter();
        player(1).character(LOUANNE_KAT_KATRAINE);
        ops.changeStep(ACTION);
    }
}
