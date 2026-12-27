package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.DieRolled;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.CloseInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.ReopenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollDieEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.FirstRerollEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TiebreakInterruptCardsEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterFtlControlRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforePilotedViperAttack;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

/**
 * "Keep Tabs on Visitor" fails with a die roll: on 4 or lower, -2 population. Player 1 is the current player.
 */
class RollAbilitiesTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());
    private static final SkillCard BEST_OF_THE_BEST_5 = new SkillCard(5, BEST_OF_THE_BEST);

    private static final SkillCard CALCULATIONS_1 = new SkillCard(1, CALCULATIONS);
    // its first roll is a 5, where "Calculations" changes what "Keep Tabs on Visitor" does, so it is offered
    private static final long      ON_THE_EDGE    = 7;

    private static final GameOptions WAIT = GameOptions.builder().waitForInterrupts(true).build();

    private GameEngine engine;

    // Helo, on his turn, rerolls the die just rolled. The window opens again on the new roll, where he can't any more.
    @Test
    void ecoOfficerRerollsADieOnHisTurn() {
        start(all(setUp(KARL_HELO_AGATHON, LAURA_ROSLIN, KARA_STARBUCK_THRACE), single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        assertEquals(EngineStatus.waiting(), engine.status(2)); // the others don't learn who answers what

        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
        assertEquals(List.of(ECO_OFFICER), engine.view().turn().dieRoll().abilities());
        assertTrue(engine.view().turn().hasUsed(1, ECO_OFFICER));
        assertPopulationAfterKeepTabsOnVisitor();
    }

    // He holds a "Calculations" too, and is asked once for either. He rerolls, and keeps the card, which the window of the
    // new roll takes where it helps.
    @Test
    void aPlayerIsAskedOnceForACardOrHisAbility() {
        start(WAIT, ON_THE_EDGE, all(setUp(KARL_HELO_AGATHON, LAURA_ROSLIN, KARA_STARBUCK_THRACE),
                single(new GiveSkillCardEvent(1, CALCULATIONS_1)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));
        engine.takeOnlyAnswers();

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class)));
        play(engine -> engine.submit(1, PlayInterruptCardEvent.pass(1).with(ECO_OFFICER, null, null)));

        val dieRoll = engine.view().turn().dieRoll();
        assertEquals(List.of(), dieRoll.cards());
        assertEquals(List.of(ECO_OFFICER), dieRoll.abilities());
        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(1).skillCards().cards());
    }

    // In a game that waits for interrupt cards, Kara Thrace holds a "Calculations" too, so she is asked at the same time
    // as Helo. Her card stays on the new roll, and "Only 1 "Calculations" card may be used per die roll", so he isn't asked
    // for his there.
    @Test
    void aPlayerUsesHisAbilityWhileAnotherHolderIsAsked() {
        val karas = new SkillCard(2, CALCULATIONS);
        startWithTwoCalculations(WAIT, karas);
        val karaCard = new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class);

        assertEquals(Optional.of(new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class),
                karaCard))), engine.pendingInput());
        play(engine -> engine.submit(1, PlayInterruptCardEvent.pass(1).with(ECO_OFFICER, null, null)));
        assertEquals(EngineStatus.waiting(), engine.status(1));
        assertEquals(EngineStatus.waiting(new AwaitingDecision(karaCard)), engine.status(3));
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, 1, karas)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        val dieRoll = engine.view().turn().dieRoll();
        assertEquals(List.of(CALCULATIONS), dieRoll.cards());
        assertEquals(List.of(ECO_OFFICER), dieRoll.abilities());
        assertEquals(Math.clamp(dieRoll.value() + 1, 1, 8), dieRoll.result());
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(1).skillCards().cards());
        assertPopulationAfterKeepTabsOnVisitor();
    }

    // The toggles pass the one question only when they pass all it offers.
    @Test
    void theTogglesPassTheCardAndTheAbilityTogether() {
        start(all(setUp(KARL_HELO_AGATHON, LAURA_ROSLIN, KARA_STARBUCK_THRACE),
                single(new GiveSkillCardEvent(1, CALCULATIONS_1)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN), ON_THE_EDGE);
        val card = PassToggles.card(CALCULATIONS);

        engine.changePassModes(1, new PassModes(Map.of(card, PassMode.PASS)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class)));
        engine.changePassModes(1, new PassModes(Map.of(card, PassMode.PASS, PassToggles.ability(ECO_OFFICER), PassMode.PASS)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(1).skillCards().cards());
        assertEquals(List.of(), engine.view().turn().dieRoll().abilities());
    }

    @Test
    void anAbilityAnswerIsChecked() {
        start(all(setUp(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA), single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        assertThrows(InvalidActionException.class,
                () -> engine.submit(1, new UseRollAbilityEvent(1, LONGSHOT, null, 9)));
        assertThrows(InvalidActionException.class, () -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
    }

    // Anders chooses the result instead of rolling. Nothing modifies it, so no window opens after it, although Roslin
    // holds a "Calculations".
    @Test
    void longshotChoosesTheResultOfARollOnHisTurn() {
        start(all(setUp(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA),
                single(new GiveSkillCardEvent(2, CALCULATIONS_1)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, new UseRollAbilityEvent(1, LONGSHOT, null, 5)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        val dieRoll = engine.view().turn().dieRoll();
        assertEquals(5, dieRoll.result());
        assertTrue(dieRoll.fixed());
        assertTrue(engine.journal().facts().stream().noneMatch(DieRolled.class::isInstance));
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(2).skillCards().cards());
        assertEquals(0, engine.view().player(1).miracleTokens());
        assertEquals(12, engine.view().boards().galactica().population());
    }

    // Gaeta rerolls the roll of "FTL Control", whoever's turn it is, once on that roll.
    @Test
    void ftlOperatorRerollsTheRollOfFtlControl() {
        start(all(setUp(LAURA_ROSLIN, FELIX_GAETA, KARA_STARBUCK_THRACE),
                all(new OpenInterruptWindowEvent(new BeforeDieRoll()), new RollDieEvent(),
                        new OpenInterruptWindowEvent(new AfterFtlControlRoll())),
                CYLONS_WIN));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(2, UseRollAbilityEvent.use(2, FTL_OPERATOR)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(2, engine.journal().facts().stream().filter(DieRolled.class::isInstance).count());
        assertEquals(List.of(FTL_OPERATOR), engine.view().turn().dieRoll().abilities());
    }

    // Gaeta's reroll is a roll on Anders' turn too: he let the first one stand, and chooses the result of the second. The
    // window opens again for nobody, as nothing modifies it.
    @Test
    void longshotChoosesTheResultOfAReroll() {
        start(all(setUp(SAMUEL_T_ANDERS, FELIX_GAETA, LAURA_ROSLIN),
                single(new GiveSkillCardEvent(3, CALCULATIONS_1)),
                all(new OpenInterruptWindowEvent(new BeforeDieRoll()), new RollDieEvent(),
                        new OpenInterruptWindowEvent(new AfterFtlControlRoll())),
                CYLONS_WIN));
        engine.takeOnlyAnswers();
        play(engine -> engine.submit(1, UseRollAbilityEvent.pass(1)));

        play(engine -> engine.submit(2, UseRollAbilityEvent.use(2, FTL_OPERATOR)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, new UseRollAbilityEvent(1, LONGSHOT, null, 8)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        val dieRoll = engine.view().turn().dieRoll();
        assertEquals(8, dieRoll.result());
        assertEquals(List.of(FTL_OPERATOR, LONGSHOT), dieRoll.abilities());
        assertEquals(1, engine.journal().facts().stream().filter(DieRolled.class::isInstance).count());
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(3).skillCards().cards());
    }

    // Kat rolls again in her Action step, and discards a card instead: 2 + 2 is 4.
    @Test
    void hotshotTakesTheReroll() {
        val discarded = new SkillCard(2, CONSOLIDATE_POWER);
        start(all(setUp(LOUANNE_KAT_KATRAINE, FELIX_GAETA, LAURA_ROSLIN),
                single(new GiveSkillCardEvent(1, discarded)),
                single(new ActionStepEvent()),
                all(new OpenInterruptWindowEvent(new BeforeDieRoll(RollFor.OTHER, 1)), new RollDieEvent(),
                        new OpenInterruptWindowEvent(new AfterFtlControlRoll())),
                CYLONS_WIN));
        play(engine -> engine.choose(1, single(new NoOpEvent(1))));
        play(engine -> engine.submit(1, UseRollAbilityEvent.pass(1)));

        play(engine -> engine.submit(2, UseRollAbilityEvent.use(2, FTL_OPERATOR)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, new UseRollAbilityEvent(1, HOTSHOT, discarded, null)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(4, engine.view().turn().dieRoll().result());
        assertEquals(1, engine.journal().facts().stream().filter(DieRolled.class::isInstance).count());
        assertEquals(List.of(), engine.view().player(1).skillCards().cards());
    }

    // "FTL Control" on Helo's turn, and both he and Gaeta (player 4) reroll: the current player, Helo, lets Gaeta reroll
    // first, and still rerolls the new roll (FAQ).
    @Test
    void theCurrentPlayerDecidesWhoRerollsFirst() {
        startWithTwoRerolls(WAIT);
        val heloAbility = new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class);
        val gaetaAbility = new PlayerDecisionEvent<>(4, UseRollAbilityEvent.class);

        assertEquals(Optional.of(new AwaitingDecisions(List.of(heloAbility, gaetaAbility))), engine.pendingInput());
        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));
        play(engine -> engine.submit(4, UseRollAbilityEvent.use(4, FTL_OPERATOR)));
        val gaetaFirst = single(new FirstRerollEvent(FTL_OPERATOR));
        assertEquals(Optional.of(new AwaitingChoice(1, Set.of(single(new FirstRerollEvent(ECO_OFFICER)), gaetaFirst))),
                engine.pendingInput());
        play(engine -> engine.choose(1, gaetaFirst));
        assertWaitingFor(new AwaitingDecision(heloAbility));
        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(3, engine.journal().facts().stream().filter(DieRolled.class::isInstance).count());
        assertEquals(List.of(FTL_OPERATOR, ECO_OFFICER), engine.view().turn().dieRoll().abilities());
        assertTrue(engine.view().turn().hasUsed(1, ECO_OFFICER));
    }

    // Without the option "Wait for interrupt cards" the first reroll counts, and the other one is offered on the new roll.
    @Test
    void theFirstInstantRerollComesFirst() {
        startWithTwoRerolls(GameOptions.DEFAULT);
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(4, UseRollAbilityEvent.use(4, FTL_OPERATOR)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(3, engine.journal().facts().stream().filter(DieRolled.class::isInstance).count());
        assertEquals(List.of(FTL_OPERATOR, ECO_OFFICER), engine.view().turn().dieRoll().abilities());
        assertEquals(0, count(scopesOpened(), FirstRerollEvent.class));
    }

    // In her Action step, Kat uses a discarded card's strength +2 instead of the roll: 2 + 2 is 4, so -2 population.
    @Test
    void hotshotUsesACardsStrengthInHerActionStep() {
        val discarded = new SkillCard(2, CONSOLIDATE_POWER);
        start(all(setUp(LOUANNE_KAT_KATRAINE, LAURA_ROSLIN, WILLIAM_ADAMA),
                single(new GiveSkillCardEvent(1, discarded)),
                single(new ActionStepEvent()),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        val pass = engine.pendingInput().map(input -> ((AwaitingChoice) input).options().stream()
                        .filter(option -> option.equals(single(new NoOpEvent(1))))
                        .findFirst().orElseThrow())
                .orElseThrow();
        play(engine -> engine.choose(1, pass));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, new UseRollAbilityEvent(1, HOTSHOT, discarded, null)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(4, engine.view().turn().dieRoll().result());
        assertTrue(engine.journal().facts().stream().noneMatch(DieRolled.class::isInstance));
        assertEquals(List.of(), engine.view().player(1).skillCards().cards());
        assertEquals(10, engine.view().boards().galactica().population());
    }

    // Player 2 attacks in Kat's Action step, and she plays "Best of the Best" on it: she rolls now, so she is offered
    // "Hotshot", whether the game waits for everyone or not.
    @Test
    void hotshotTakesTheBestOfTheBestShePlaysOnAnotherPlayersAttack() {
        for (val options : List.of(GameOptions.DEFAULT, WAIT)) {
            val discarded = new SkillCard(2, CONSOLIDATE_POWER);
            attackInKatsActionStep(options, discarded);

            assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class)));
            play(engine -> engine.submit(1, PlayInterruptCardEvent.play(1, BEST_OF_THE_BEST_5)));
            assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
            play(engine -> engine.submit(1, new UseRollAbilityEvent(1, HOTSHOT, discarded, null)));

            assertEquals(new Finished(CYLONS), engine.status(1));
            assertEquals(1, engine.view().turn().dieRoll().roller());
            assertEquals(4, engine.view().turn().dieRoll().result());
            assertTrue(engine.journal().facts().stream().noneMatch(DieRolled.class::isInstance));
        }
    }

    // Without her "Best of the Best" player 2 rolls.
    @Test
    void hotshotDoesNotTakeAnotherPlayersAttack() {
        val kept = new SkillCard(2, CONSOLIDATE_POWER);
        attackInKatsActionStep(WAIT, kept);

        assertThrows(InvalidActionException.class,
                () -> engine.submit(1, PlayInterruptCardEvent.pass(1).with(HOTSHOT, kept, null)));
        play(engine -> engine.submit(1, PlayInterruptCardEvent.pass(1)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(2, engine.view().turn().dieRoll().roller());
        assertEquals(1, engine.journal().facts().stream().filter(DieRolled.class::isInstance).count());
        assertTrue(engine.view().player(1).skillCards().cards().contains(kept));
    }

    // In a game that waits they both answer first. The current player keeps Kara Thrace's "Calculations", and once it has
    // resolved Helo is offered what is left: his ability, not a second "Calculations".
    @Test
    void aGameThatWaitsOffersTheAbilityAgainAfterACard() {
        val karas = new SkillCard(2, CALCULATIONS);
        startWithTwoCalculations(WAIT, karas);

        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, 1, karas)));
        assertEquals(EngineStatus.waiting(new AwaitingDecision(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class))),
                engine.status(1));
        play(engine -> engine.submit(1, PlayInterruptCardEvent.play(1, 1, CALCULATIONS_1)));
        play(engine -> engine.choose(1, single(new TiebreakInterruptCardsEvent(new PlayedInterruptCard(3, karas, 1)))));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(CALCULATIONS), engine.view().turn().dieRoll().cards());
        assertEquals(List.of(ECO_OFFICER), engine.view().turn().dieRoll().abilities());
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(1).skillCards().cards());
        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
    }

    // Without the option "Wait for interrupt cards" they are asked at once too, and Kara Thrace's card closes the window.
    // Once it has resolved, Helo is asked again for what is left: his ability, not a second "Calculations".
    @Test
    void anAbilityIsUsedAfterAnotherPlayersInstantCard() {
        val karas = new SkillCard(2, CALCULATIONS);
        startWithTwoCalculations(GameOptions.DEFAULT, karas);
        engine.takeOnlyAnswers();
        assertEquals(Optional.of(new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(1, PlayInterruptCardEvent.class),
                new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class)))), engine.pendingInput());

        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, 1, karas)));
        assertEquals(List.of(CALCULATIONS), engine.view().turn().dieRoll().cards());
        assertEquals(1, count(scopesOpened(), CloseInterruptWindowEvent.class));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class)));
        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        val dieRoll = engine.view().turn().dieRoll();
        assertEquals(List.of(CALCULATIONS), dieRoll.cards());
        assertEquals(List.of(ECO_OFFICER), dieRoll.abilities());
        assertEquals(Math.clamp(dieRoll.value() + 1, 1, 8), dieRoll.result());
        assertEquals(List.of(CALCULATIONS_1), engine.view().player(1).skillCards().cards());
        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
    }

    // Helo's reroll comes first and closes the window to Kara Thrace's card. The new roll opens a window of its own.
    @Test
    void anInstantAbilityClosesTheWindowToTheCards() {
        val karas = new SkillCard(2, CALCULATIONS);
        startWithTwoCalculations(GameOptions.DEFAULT, karas);

        play(engine -> engine.submit(1, PlayInterruptCardEvent.pass(1).with(ECO_OFFICER, null, null)));
        assertThrows(InvalidActionException.class, () -> engine.submit(3, PlayInterruptCardEvent.play(3, 1, karas)));
        play(engine -> engine.submit(3, PlayInterruptCardEvent.pass(3)));

        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
        assertEquals(List.of(ECO_OFFICER), engine.view().turn().dieRoll().abilities());
        assertEquals(0, count(scopesOpened(), ReopenInterruptWindowEvent.class));
    }

    @Test
    void anAbilityPassedAfterACardIsNotAskedForAgain() {
        val karas = new SkillCard(2, CALCULATIONS);
        startWithTwoCalculations(GameOptions.DEFAULT, karas);
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, 1, karas)));
        play(engine -> engine.submit(1, UseRollAbilityEvent.pass(1)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(1, count(scopesOpened(), RollDieEvent.class));
        assertEquals(1, count(scopesOpened(), ReopenInterruptWindowEvent.class));
    }

    // The card has resolved by then, so it is spent, and the result is still the one Anders chose.
    @Test
    void longshotAfterAnInstantStrategicPlanningSpendsTheCard() {
        val planning = new SkillCard(3, STRATEGIC_PLANNING);
        start(all(setUp(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA),
                single(new GiveSkillCardEvent(2, planning)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, planning)));
        play(engine -> engine.submit(1, new UseRollAbilityEvent(1, LONGSHOT, null, 5)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(5, engine.view().turn().dieRoll().result());
        assertEquals(List.of(), engine.view().player(2).skillCards().cards());
    }

    // Nothing modifies the face he chose first, so the card isn't offered again.
    @Test
    void anInstantLongshotKeepsTheStrategicPlanningInHand() {
        val planning = new SkillCard(3, STRATEGIC_PLANNING);
        start(all(setUp(SAMUEL_T_ANDERS, LAURA_ROSLIN, WILLIAM_ADAMA),
                single(new GiveSkillCardEvent(2, planning)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(1, new UseRollAbilityEvent(1, LONGSHOT, null, 5)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(5, engine.view().turn().dieRoll().result());
        assertEquals(List.of(planning), engine.view().player(2).skillCards().cards());
    }

    // One answer is his card or his ability. The card closes the window to Kara Thrace, and he is asked for his ability
    // once it has resolved.
    @Test
    void anInstantCardLeavesItsPlayerHisAbility() {
        val karas = new SkillCard(2, CALCULATIONS);
        startWithTwoCalculations(GameOptions.DEFAULT, karas);
        engine.takeOnlyAnswers();

        assertThrows(InvalidActionException.class,
                () -> engine.submit(1, PlayInterruptCardEvent.play(1, 1, CALCULATIONS_1).with(ECO_OFFICER, null, null)));
        play(engine -> engine.submit(1, PlayInterruptCardEvent.play(1, 1, CALCULATIONS_1)));
        assertEquals(EngineStatus.waiting(new AwaitingDecision(new PlayerDecisionEvent<>(1, UseRollAbilityEvent.class))),
                engine.status(1));
        assertEquals(EngineStatus.waiting(), engine.status(3));
        play(engine -> engine.submit(1, UseRollAbilityEvent.use(1, ECO_OFFICER)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(ECO_OFFICER), engine.view().turn().dieRoll().abilities());
        assertEquals(List.of(karas), engine.view().player(3).skillCards().cards());
    }

    private void startWithTwoCalculations(GameOptions options, SkillCard karas) {
        start(options, ON_THE_EDGE, all(setUp(KARL_HELO_AGATHON, LAURA_ROSLIN, KARA_STARBUCK_THRACE),
                all(new GiveSkillCardEvent(1, CALCULATIONS_1), new GiveSkillCardEvent(3, karas)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));
    }

    private void attackInKatsActionStep(GameOptions options, SkillCard card) {
        start(options, 42, all(setUp(LOUANNE_KAT_KATRAINE, LAURA_ROSLIN, WILLIAM_ADAMA),
                all(new GiveSkillCardEvent(1, card), new GiveSkillCardEvent(1, BEST_OF_THE_BEST_5)),
                single(new ActionStepEvent()),
                all(new OpenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 2)), new RollDieEvent()),
                CYLONS_WIN));
        play(engine -> engine.choose(1, single(new NoOpEvent(1))));
    }

    private static Followup setUp(Character first, Character second, Character third) {
        return all(
                new SelectCharacterEvent(1, first),
                new SelectCharacterEvent(2, second),
                new SelectCharacterEvent(3, third),
                new CreateDestinyDeckEvent());
    }

    private void start(Followup script) {
        start(script, 42);
    }

    private void startWithTwoRerolls(GameOptions options) {
        engine = new GameEngine(4, Randomness.seeded(42), ObjectiveCard.KOBOL, options, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, KARL_HELO_AGATHON), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new SelectCharacterEvent(4, FELIX_GAETA),
                        new CreateDestinyDeckEvent()),
                all(new OpenInterruptWindowEvent(new BeforeDieRoll()), new RollDieEvent(),
                        new OpenInterruptWindowEvent(new AfterFtlControlRoll())),
                CYLONS_WIN)));
        assertRestoresTheSameGame();
    }

    private void start(Followup script, long seed) {
        start(GameOptions.DEFAULT, seed, script);
    }

    private void start(GameOptions options, long seed, Followup script) {
        engine = new GameEngine(3, Randomness.seeded(seed), ObjectiveCard.KOBOL, options, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertPopulationAfterKeepTabsOnVisitor() {
        val lost = engine.view().turn().dieRoll().result() <= 4 ? 2 : 0;
        assertEquals(12 - lost, engine.view().boards().galactica().population());
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(snapshot(engine), snapshot(restored));
        assertEquals(statuses(engine), statuses(restored));
    }

    private List<Event> scopesOpened() {
        return engine.journal().entries().stream()
                .filter(ScopeOpened.class::isInstance)
                .map(entry -> ((ScopeOpened) entry).event())
                .toList();
    }

    private static long count(List<Event> events, Class<?> type) {
        return events.stream().filter(type::isInstance).count();
    }

    // The view is the game itself.
    private static GameSnapshot snapshot(GameEngine engine) {
        return GameSnapshot.of((Game) engine.view());
    }

    private static List<EngineStatus> statuses(GameEngine engine) {
        return IntStream.rangeClosed(1, engine.view().players().size()).mapToObj(engine::status).toList();
    }
}
