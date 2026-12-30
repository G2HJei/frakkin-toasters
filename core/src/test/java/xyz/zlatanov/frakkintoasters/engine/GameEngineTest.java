package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ChoiceMade;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.EventInjected;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.OnlyAnswerTaken;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.TimeAdded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.WaitRevealed;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ResearchLabEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.LeaveBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceInSetupLocationEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndTurnEvent;
import xyz.zlatanov.frakkintoasters.event.turn.StartGameEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.engine.journal.Journal.ROOT_SCOPE;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_5;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.discardExactly;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FOOD;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.FUEL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.LAUNCH_SCOUT;

class GameEngineTest {

    private static final PlayerDecisionEvent<SelectCharacterEvent> PLAYER_1_SELECTS =
            new PlayerDecisionEvent<>(1, SelectCharacterEvent.class);
    private static final PlayerDecisionEvent<SelectCharacterEvent> PLAYER_2_SELECTS =
            new PlayerDecisionEvent<>(2, SelectCharacterEvent.class);
    private static final PlayerDecisionEvent<DrawSkillCardsEvent>  PLAYER_2_DRAWS_2 =
            new PlayerDecisionEvent<>(2, DrawSkillCardsEvent.class, DRAW_EXACTLY_2);

    // More than enough to damage all six Galactica locations: the fuel and food tokens go back into the deck.
    private static final int DAMAGE_DRAWS = 30;

    private static final Followup CAIN_SETUP   = one(
            new PlaceInSetupLocationEvent(1, PEGASUS_CIC),
            new PlaceInSetupLocationEvent(1, COMMAND));
    private static final Followup FUEL_OR_FOOD = one(new LoseResourceEvent(FUEL, 1), new LoseResourceEvent(FOOD, 1));
    // Only the end of the game empties the agenda, so a script that plays to the end has to end the game.
    private static final Followup CYLONS_WIN   = single(new CylonsWinEvent());

    // Helena Cain has two setup locations, so selecting her queues a choice, which runs before player 2's decision.
    private static final Followup SCRIPT = all(
            single(PLAYER_1_SELECTS),
            single(PLAYER_2_SELECTS),
            single(PLAYER_2_DRAWS_2),
            FUEL_OR_FOOD,
            single(new NoOpEvent(3)),
            CYLONS_WIN);

    // The answers that play SCRIPT to the end, one per pause.
    private static final List<Consumer<GameEngine>> INPUTS = List.of(
            engine -> engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN)),
            engine -> engine.choose(1, single(new PlaceInSetupLocationEvent(1, COMMAND))),
            engine -> engine.submit(2, new SelectCharacterEvent(2, LAURA_ROSLIN)),
            engine -> engine.submit(2, new DrawSkillCardsEvent(2, Map.of(POLITICS, 2))),
            engine -> engine.choose(1, single(new LoseResourceEvent(FUEL, 1))));

    private GameEngine engine = start(SCRIPT);

    @Test
    void aScriptRunsThroughSubmitAndChooseAlone() {
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));

        assertWaitingFor(new AwaitingChoice(1, options(CAIN_SETUP)));
        engine.choose(1, single(new PlaceInSetupLocationEvent(1, COMMAND)));
        assertEquals(Optional.of(COMMAND), engine.view().locate(HELENA_CAIN));

        assertWaitingFor(new AwaitingDecision(PLAYER_2_SELECTS));
        engine.submit(2, new SelectCharacterEvent(2, LAURA_ROSLIN));
        assertEquals(Optional.of(PRESIDENTS_OFFICE), engine.view().locate(LAURA_ROSLIN));

        assertWaitingFor(new AwaitingDecision(PLAYER_2_DRAWS_2));
        engine.submit(2, new DrawSkillCardsEvent(2, Map.of(POLITICS, 2)));
        assertEquals(2, engine.view().player(2).skillCards().size());

        // The options name no player, so the current player chooses.
        assertWaitingFor(new AwaitingChoice(1, options(FUEL_OR_FOOD)));
        val fuel = engine.view().boards().galactica().fuel();
        engine.choose(1, single(new LoseResourceEvent(FUEL, 1)));
        assertEquals(fuel - 1, engine.view().boards().galactica().fuel());

        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    // A submitted event is logged under the player who submitted it, a queued one under its own player if it has one.
    @Test
    void theJournalNestsEachEventUnderTheEventThatQueuedIt() {
        playScript();

        assertEquals(List.of(
                        new ScopeOpened(1, ROOT_SCOPE, new ScriptEvent(SCRIPT), 1),
                        new ScopeClosed(1, SCRIPT),
                        new ScopeOpened(2, 1, new SelectCharacterEvent(1, HELENA_CAIN), 1),
                        new ScopeClosed(2, CAIN_SETUP),
                        new ChoiceMade(2, 1, single(new PlaceInSetupLocationEvent(1, COMMAND))),
                        new ScopeOpened(3, 2, new PlaceInSetupLocationEvent(1, COMMAND), 1),
                        new ScopeClosed(3, NONE),
                        new ScopeOpened(4, 1, new SelectCharacterEvent(2, LAURA_ROSLIN), 2),
                        new ScopeClosed(4, NONE),
                        new ScopeOpened(5, 1, new DrawSkillCardsEvent(2, Map.of(POLITICS, 2), DRAW_EXACTLY_2), 2),
                        new ScopeClosed(5, NONE),
                        new ChoiceMade(1, 1, single(new LoseResourceEvent(FUEL, 1))),
                        new ScopeOpened(6, 1, new LoseResourceEvent(FUEL, 1), 1),
                        new ScopeClosed(6, NONE),
                        new ScopeOpened(7, 1, new NoOpEvent(3), 3),
                        new ScopeClosed(7, NONE),
                        new ScopeOpened(8, 1, new CylonsWinEvent(), 1),
                        new ScopeClosed(8, NONE)),
                engine.journal().entries().stream().filter(e -> !(e instanceof FactRecorded)).toList());
    }

    @Test
    void everyPlayerSeesAnInputThatIsNotSecret() {
        val expected = EngineStatus.waiting(new AwaitingDecision(PLAYER_1_SELECTS));
        assertEquals(List.of(expected, expected, expected), List.of(engine.status(1), engine.status(2), engine.status(3)));
    }

    @Test
    void onlyThePlayerOfTheDecisionCanAnswerIt() {
        assertRejected(() -> engine.submit(2, new SelectCharacterEvent(2, HELENA_CAIN)));
    }

    @Test
    void aDecisionTakesOnlyItsKindOfEvent() {
        assertRejected(() -> engine.submit(1, new NoOpEvent(1)));
    }

    @Test
    void aPlayerCanSubmitOnlyTheirOwnPlayerEvent() {
        assertRejected(() -> engine.submit(1, new SelectCharacterEvent(3, HELENA_CAIN)));
    }

    @Test
    void anInvalidEventIsRejected() {
        assertRejected(() -> engine.submit(1, new SelectCharacterEvent(1, CAPRICA_SIX))); // no Cylon Leader with 3 players
    }

    @Test
    void aRejectedEventCanBeFollowedByAValidOne() {
        assertRejected(() -> engine.submit(1, new SelectCharacterEvent(1, CAPRICA_SIX)));
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        assertWaitingFor(new AwaitingChoice(1, options(CAIN_SETUP)));
    }

    @Test
    void aDecisionCantBeAnsweredWithAChoice() {
        assertRejected(() -> engine.choose(1, single(new SelectCharacterEvent(1, HELENA_CAIN))));
    }

    @Test
    void aChoiceCantBeAnsweredWithAnEvent() {
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        assertRejected(() -> engine.submit(1, new PlaceInSetupLocationEvent(1, COMMAND)));
    }

    @Test
    void onlyTheChooserCanChoose() {
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        assertRejected(() -> engine.choose(2, single(new PlaceInSetupLocationEvent(1, COMMAND))));
    }

    @Test
    void onlyAnOptionCanBeChosen() {
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        assertRejected(() -> engine.choose(1, single(new PlaceInSetupLocationEvent(1, ADMIRALS_QUARTERS))));
    }

    @Test
    void theConstraintsOfTheDecisionReplaceTheClients() {
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        engine.choose(1, single(new PlaceInSetupLocationEvent(1, COMMAND)));
        engine.submit(2, new SelectCharacterEvent(2, LAURA_ROSLIN));

        val fiveCards = Map.of(POLITICS, 3, LEADERSHIP, 2);
        assertRejected(() -> engine.submit(2, new DrawSkillCardsEvent(2, fiveCards)));
        assertRejected(() -> engine.submit(2, new DrawSkillCardsEvent(2, fiveCards, DRAW_EXACTLY_5)));

        engine.submit(2, new DrawSkillCardsEvent(2, Map.of(POLITICS, 2), DRAW_EXACTLY_5));
        assertEquals(2, engine.view().player(2).skillCards().size());
    }

    @Test
    void aDecisionOnAnInterfaceTakesAnyEventThatImplementsIt() {
        engine = start(all(single(PLAYER_1_SELECTS), single(new PlayerDecisionEvent<>(1, ActionEvent.class)), CYLONS_WIN));
        engine.submit(1, new SelectCharacterEvent(1, GAIUS_BALTAR));

        assertRejected(() -> engine.submit(1, new NoOpEvent(1)));
        assertRejected(() -> engine.submit(1, new CommandEvent(1))); // Gaius Baltar is in the "Research Lab"
        engine.submit(1, new ResearchLabEvent(1, ENGINEERING));

        assertEquals(1, engine.view().player(1).skillCards().size());
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    @Test
    void aFinishedGameTakesNoInput() {
        engine = start(CYLONS_WIN);

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertThrows(InvalidActionException.class, () -> engine.submit(1, new NoOpEvent(1)));
        assertThrows(InvalidActionException.class, () -> engine.choose(1, single(new NoOpEvent(1))));
    }

    // An anytime event answers nothing: the decision stays pending, and the journal marks it as run ahead of it.
    @Test
    void anAnytimeEventRunsAheadOfThePendingDecision() {
        val before = engine.journal().size();

        engine.submit(2, new AnytimeTestEvent(2));

        assertFalse(engine.view().player(2).hasMiracleToken());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
        assertEquals(new EventInjected(new AnytimeTestEvent(2)), engine.journal().entries().get(before));
        assertEquals(new ScopeOpened(2, ROOT_SCOPE, new AnytimeTestEvent(2), 2), scopesOpened().get(1));
        assertRestoresTheSameGame();
    }

    @Test
    void anAnytimeEventRunsAheadOfAPendingChoice() {
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));

        engine.submit(3, new AnytimeTestEvent(3));

        assertFalse(engine.view().player(3).hasMiracleToken());
        assertWaitingFor(new AwaitingChoice(1, options(CAIN_SETUP)));
        assertRestoresTheSameGame();
        engine.choose(1, single(new PlaceInSetupLocationEvent(1, COMMAND)));
        assertWaitingFor(new AwaitingDecision(PLAYER_2_SELECTS));
    }

    // A player who isn't asked doesn't learn about a secret decision, and can still act at any time.
    @Test
    void anAnytimeEventRunsAheadOfASecretDecision() {
        val secret = new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class);
        engine = start(all(single(secret), CYLONS_WIN));

        engine.submit(1, new AnytimeTestEvent(1));

        assertFalse(engine.view().player(1).hasMiracleToken());
        assertEquals(EngineStatus.waiting(), engine.status(1));
        assertEquals(EngineStatus.waiting(new AwaitingDecision(secret)), engine.status(2));
        assertRestoresTheSameGame();
    }

    @Test
    void undoTakesBackAnAnytimeEventOnItsOwn() {
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        val beforeIt = engine.journal().entries();
        engine.submit(3, new AnytimeTestEvent(3));

        engine.undo();

        assertEquals(withTrace(beforeIt, null), engine.journal().entries());
        assertTrue(engine.view().player(3).hasMiracleToken());
        assertWaitingFor(new AwaitingChoice(1, options(CAIN_SETUP)));
    }

    // Each undo goes back one pause here, as each asks for one of two answers or more, and the second takes the trace
    // of the first back with the input after it.
    @Test
    void eachUndoGoesBackAPauseAndLeavesOneTrace() {
        playScript();

        engine.undo(2);
        assertWaitingFor(new AwaitingChoice(1, options(FUEL_OR_FOOD)));
        engine.undo(2);

        assertWaitingFor(new AwaitingDecision(PLAYER_2_DRAWS_2));
        val entries = engine.journal().entries();
        assertEquals(List.of(new Undone(2)), entries.stream().filter(Undone.class::isInstance).toList());
        assertEquals(new Undone(2), entries.getLast());
        assertRestoresTheSameGame();
    }

    // The pass is player 1's only answer, so there was nothing to decide there.
    @Test
    void undoGoesBackPastADecisionWithASingleAnswer() {
        engine = start(PASS_THEN_SELECT);
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.submit(1, new NoOpEvent(1));

        engine.undo();

        assertEquals(withTrace(beforeTheSelection, null), engine.journal().entries());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
        assertRestoresTheSameGame();
    }

    @Test
    void undoGoesBackPastAChoiceOfOneOption() {
        val pass = new OneOf(Set.of(single(new NoOpEvent(1))));
        engine = start(all(single(PLAYER_1_SELECTS), pass, single(PLAYER_2_SELECTS), CYLONS_WIN));
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.choose(1, single(new NoOpEvent(1)));

        engine.undo();

        assertEquals(withTrace(beforeTheSelection, null), engine.journal().entries());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
    }

    // It has two answers, but standing at it would show the table that player 2 may play a card.
    @Test
    void undoAlwaysGoesBackPastASecretDecision() {
        val secret = new PlayerDecisionEvent<>(2, SecretTestEvent.class);
        engine = start(all(single(PLAYER_1_SELECTS), single(secret), single(PLAYER_2_SELECTS), CYLONS_WIN));
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        assertEquals(2, LegalAnswers.of(engine.view(), secret).events().size());
        engine.submit(2, new SecretTestEvent(2, true));

        engine.undo();

        assertEquals(withTrace(beforeTheSelection, null), engine.journal().entries());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
    }

    // Seat 2 is a bot's, which would only answer its pauses again: the undo goes on back to player 1's choice.
    @Test
    void undoGoesBackPastTheBotsInputsToAPersons() {
        INPUTS.getFirst().accept(engine);
        val beforeTheChoice = engine.journal().entries();
        INPUTS.subList(1, 4).forEach(input -> input.accept(engine));
        assertWaitingFor(new AwaitingChoice(1, options(FUEL_OR_FOOD)));

        engine.undo(1, Set.of(2));

        assertEquals(withTrace(beforeTheChoice, 1), engine.journal().entries());
        assertWaitingFor(new AwaitingChoice(1, options(CAIN_SETUP)));
        assertRestoresTheSameGame();
    }

    // The bot's anytime event stands at player 1's pause, but undoing it alone would let the bot do it again.
    @Test
    void undoTakesBackABotsAnytimeEventWithThePersonsInputBeforeIt() {
        val atTheStart = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        engine.submit(3, new AnytimeTestEvent(3));

        engine.undo(null, Set.of(3));

        assertEquals(withTrace(atTheStart, null), engine.journal().entries());
        assertTrue(engine.view().player(3).hasMiracleToken());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
        assertRestoresTheSameGame();
    }

    @Test
    void anUndoWithOnlyTheBotsInputsBehindIsRejected() {
        INPUTS.subList(0, 2).forEach(input -> input.accept(engine));

        assertRejected(() -> engine.undo(null, Set.of(1)));
        assertWaitingFor(new AwaitingDecision(PLAYER_2_SELECTS));
    }

    @Test
    void anUndoWithNoEarlierPauseThatAsksIsRejected() {
        engine = start(all(single(PLAYER_1_PASSES), single(PLAYER_2_SELECTS), CYLONS_WIN));
        engine.submit(1, new NoOpEvent(1));

        assertRejected(engine::undo);
        assertWaitingFor(new AwaitingDecision(PLAYER_2_SELECTS));
    }

    @Test
    void anInvalidAnytimeEventIsRejected() {
        engine.submit(2, new AnytimeTestEvent(2));

        assertRejected(() -> engine.submit(2, new AnytimeTestEvent(2))); // he has no miracle token left
    }

    @Test
    void aPlayerCanSubmitOnlyHisOwnAnytimeEvent() {
        assertRejected(() -> engine.submit(1, new AnytimeTestEvent(2)));
    }

    @Test
    void aFinishedGameTakesNoAnytimeEvent() {
        engine = start(CYLONS_WIN);

        assertThrows(InvalidActionException.class, () -> engine.submit(1, new AnytimeTestEvent(1)));
    }

    @Test
    void restoreGivesTheSameGameAtEveryPause() {
        assertRestoresTheSameGame();
        for (val input : INPUTS) {
            input.accept(engine);
            assertRestoresTheSameGame();
        }
        assertEquals(new Finished(CYLONS), GameEngine.restore(engine.journal()).status(1));
    }

    // The restored journal goes on with the next scope ids, and the original doesn't see what the restored game adds.
    @Test
    void aRestoredGameGoesOnLikeTheOriginal() {
        val fullJournal = start(SCRIPT);
        INPUTS.forEach(input -> input.accept(fullJournal));

        for (int pause = 0; pause < INPUTS.size(); pause++) {
            val restored = GameEngine.restore(engine.journal());
            INPUTS.subList(pause, INPUTS.size()).forEach(input -> input.accept(restored));
            assertEquals(fullJournal.journal().entries(), restored.journal().entries(), "restored at pause " + pause);

            INPUTS.get(pause).accept(engine);
        }
        assertEquals(fullJournal.journal().entries(), engine.journal().entries());
    }

    // The picked option hasn't run yet.
    @Test
    void aJournalThatEndsInTheMiddleOfARunCantBeRestored() {
        playScript();
        val entries = engine.journal().entries();
        val choice = new ChoiceMade(2, 1, single(new PlaceInSetupLocationEvent(1, COMMAND)));
        val upToTheChoice = new Journal(entries.subList(0, entries.indexOf(choice) + 1));

        assertThrows(IllegalArgumentException.class, () -> GameEngine.restore(upToTheChoice));
    }

    @Test
    void anEventThatThrowsInTheMiddleOfAChainRollsBackTheWholeInput() {
        engine = start(all(single(PLAYER_1_SELECTS), single(new LoseResourceEvent(FOOD, 1)), single(new FailingEvent())));

        val failure = assertRolledBack(() -> engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH)));

        assertInstanceOf(IllegalStateException.class, failure.getCause());
        assertEquals(Optional.empty(), engine.view().locate(SAUL_TIGH));
    }

    @Test
    void aQueuedEventThatFailsValidationRollsBackTheInput() {
        engine = start(all(single(PLAYER_1_SELECTS), single(new LeaveBrigEvent(1, COMMAND))));

        assertRolledBack(() -> engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH)));
    }

    @Test
    void anInputThatLeavesNothingToRunBeforeTheGameEndsRollsBack() {
        engine = start(single(PLAYER_1_SELECTS));

        assertRolledBack(() -> engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH)));
    }

    @Test
    void aChoiceThatRolledBackCanBeAnsweredWithTheOtherOption() {
        val failing = single(new FailingEvent());
        engine = start(all(one(single(new NoOpEvent(1)), failing), CYLONS_WIN));

        assertRolledBack(() -> engine.choose(1, failing));
        engine.choose(1, single(new NoOpEvent(1)));

        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    // "If six or more locations on Galactica have damage tokens on them at the same time, then Galactica is destroyed and
    // the Cylons immediately win." (rule 16.1)
    @Test
    void aCylonWinEndsTheGameRightAway() {
        destroyGalactica();

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(Optional.of(CYLONS), engine.view().outcome());
        val galactica = engine.view().boards().galactica();
        assertEquals(6, GALACTICA.locations().stream().filter(galactica::isDamaged).count());

        // The damage that destroyed Galactica queued the win, and nothing ran after it: not the other damage, nor
        // player 2's decision.
        val scopes = scopesOpened();
        val win = scopes.getLast();
        val destroyed = scopes.get(scopes.size() - 2);
        assertEquals(new CylonsWinEvent(), win.event());
        assertEquals(new DamageGalacticaEvent(), destroyed.event());
        assertEquals(destroyed.scopeId(), win.parentId());
        assertTrue(scopes.stream().filter(scope -> scope.event() instanceof DamageGalacticaEvent).count() < DAMAGE_DRAWS);
    }

    // The journal records the win with the event that caused it, so restore doesn't run the win checks.
    @Test
    void theWinIsRecordedAsAFollowupOfTheEventThatCausedIt() {
        destroyGalactica();

        val destroyed = scopesOpened().reversed().get(1).scopeId();
        assertTrue(engine.journal().entries().contains(new ScopeClosed(destroyed, single(new CylonsWinEvent()))));
    }

    @Test
    void aWonGameRestoresAsFinished() {
        destroyGalactica();

        assertRestoresTheSameGame();
        assertEquals(new Finished(CYLONS), GameEngine.restore(engine.journal()).status(2));
    }

    @Test
    void aWonGameTakesNoInput() {
        destroyGalactica();

        assertThrows(InvalidActionException.class, () -> engine.submit(2, new SelectCharacterEvent(2, LAURA_ROSLIN)));
    }

    // "If at least one resource (food, fuel, morale, or population) is depleted to 0 at the end of a player's turn, the
    // game immediately ends and the Cylons win." (rule 16.1)
    @Test
    void theCylonsWinWhenAResourceIsDepletedAtTheEndOfATurn() {
        engine = start(all(new LoseResourceEvent(FUEL, 8), new EndTurnEvent()));

        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    @Test
    void aDecisionCanHaveConstraintsOnlyOnAConstrainedEvent() {
        assertThrows(FrakCallTheAdmiralException.class,
                () -> start(single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class, DRAW_EXACTLY_2))));
    }

    @Test
    void theAgendaCantRunOutBeforeTheGameEnds() {
        assertThrows(FrakCallTheAdmiralException.class, () -> start(single(new NoOpEvent(1))));
    }

    @Test
    void theOptionsOfAChoiceCantNameDifferentPlayers() {
        assertThrows(FrakCallTheAdmiralException.class, () -> start(one(new NoOpEvent(1), new NoOpEvent(2))));
    }

    @Test
    void thePendingScopeIsTheEventThatQueuedTheInput() {
        val engine = GameEngine.start(4, 42L);

        // the character choices come from the start of the game
        assertInstanceOf(StartGameEvent.class, engine.pendingScope().orElseThrow().event());
        assertEquals(engine.pendingScope(), GameEngine.restore(engine.journal(), 42L).pendingScope());
    }

    private static final PlayerDecisionEvent<NoOpEvent> PLAYER_1_PASSES = new PlayerDecisionEvent<>(1, NoOpEvent.class);
    private static final Followup                       PASS_THEN_SELECT = all(single(PLAYER_1_SELECTS),
            single(PLAYER_1_PASSES), single(PLAYER_2_SELECTS), CYLONS_WIN);

    // The pass is player 1's only answer: it runs under him, after the mark that the engine gave it.
    @Test
    void theEngineTakesTheOnlyAnswerOfADecisionItself() {
        engine = start(PASS_THEN_SELECT).takeOnlyAnswers();

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertWaitingFor(new AwaitingDecision(PLAYER_2_SELECTS));
        val entries = engine.journal().entries();
        val taken = entries.indexOf(new OnlyAnswerTaken(1));
        val answer = (ScopeOpened) entries.get(taken + 1);
        assertEquals(List.of(1, new NoOpEvent(1), 1), List.of(answer.parentId(), answer.event(), answer.actor()));
        assertRestoresTheSameGame();
    }

    @Test
    void anEngineAsksForAnOnlyAnswerUnlessItTakesThem() {
        engine = start(PASS_THEN_SELECT);

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertWaitingFor(new AwaitingDecision(PLAYER_1_PASSES));
    }

    // It takes them from the next input on, so a restored game stays at its pause.
    @Test
    void thePauseTheEngineStandsAtStaysWhenItStartsTakingOnlyAnswers() {
        engine = start(all(single(PLAYER_1_PASSES), CYLONS_WIN)).takeOnlyAnswers();

        assertWaitingFor(new AwaitingDecision(PLAYER_1_PASSES));
        engine.submit(1, new NoOpEvent(1));
        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    @Test
    void undoGoesBackPastAnAnswerTheEngineTook() {
        engine = start(PASS_THEN_SELECT).takeOnlyAnswers();
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        val restored = GameEngine.restore(engine.journal());

        engine.undo();
        restored.undo();

        assertEquals(withTrace(beforeTheSelection, null), engine.journal().entries());
        assertEquals(withTrace(beforeTheSelection, null), restored.journal().entries());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
    }

    // A choice of one option is built to ask: one(...) would run it without asking.
    @Test
    void aChoiceOfOneOptionIsAsked() {
        val pass = new OneOf(Set.of(single(new NoOpEvent(1))));
        engine = start(all(single(PLAYER_1_SELECTS), pass, CYLONS_WIN)).takeOnlyAnswers();

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertWaitingFor(new AwaitingChoice(1, pass.options()));
    }

    // Discarding the whole hand has one way, discarding one of two equal cards two: he picks by position.
    @Test
    void aPickOfEveryElementIsTakenAndAPickAmongEqualCardsIsAsked() {
        val scout = new SkillCard(1, LAUNCH_SCOUT);
        val discardOne = new PlayerDecisionEvent<>(1, DiscardSkillCardsEvent.class, discardExactly(1));
        engine = start(all(
                single(PLAYER_1_SELECTS),
                all(new GiveSkillCardEvent(1, scout), new GiveSkillCardEvent(1, new SkillCard(2, EXECUTIVE_ORDER))),
                single(new PlayerDecisionEvent<>(1, DiscardSkillCardsEvent.class, discardExactly(2))),
                all(new GiveSkillCardEvent(1, scout), new GiveSkillCardEvent(1, scout)),
                single(discardOne),
                CYLONS_WIN)).takeOnlyAnswers();

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertWaitingFor(new AwaitingDecision(discardOne));
        assertEquals(List.of(scout, scout), engine.view().player(1).skillCards().cards());
        assertRestoresTheSameGame();
    }

    @Test
    void aJournalThatEndsBeforeTheOnlyAnswerRanCantBeRestored() {
        engine = start(PASS_THEN_SELECT).takeOnlyAnswers();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        val entries = engine.journal().entries();

        val upToTheMark = new Journal(entries.subList(0, entries.indexOf(new OnlyAnswerTaken(1)) + 1));

        assertThrows(IllegalArgumentException.class, () -> GameEngine.restore(upToTheMark));
    }

    private static final PlayerDecisionEvent<SecretTestEvent> PLAYER_2_MAY_PLAY =
            new PlayerDecisionEvent<>(2, SecretTestEvent.class);
    private static final PlayerDecisionEvent<SecretTestEvent> PLAYER_3_MAY_PLAY =
            new PlayerDecisionEvent<>(3, SecretTestEvent.class);

    private static Followup atOnce(PlayerDecisionEvent<?>... decisions) {
        return all(single(PLAYER_1_SELECTS), single(new SimultaneousDecisionsEvent(List.of(decisions))),
                single(PLAYER_2_SELECTS), CYLONS_WIN);
    }

    @Test
    void aSetAsksItsPlayersAtOnceAndShowsTheOthersNothing() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertEquals(Optional.of(new AwaitingDecisions(List.of(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY))),
                engine.pendingInput());
        assertEquals(List.of(EngineStatus.waiting(), EngineStatus.waiting(new AwaitingDecision(PLAYER_2_MAY_PLAY)),
                EngineStatus.waiting(new AwaitingDecision(PLAYER_3_MAY_PLAY))), statuses(engine));
        engine.submit(3, new SecretTestEvent(3, true));
        assertEquals(List.of(EngineStatus.waiting(), EngineStatus.waiting(new AwaitingDecision(PLAYER_2_MAY_PLAY)),
                EngineStatus.waiting()), statuses(engine));
    }

    @Test
    void theAnswersOfASetGiveTheSameGameInAnyOrder() {
        val inOrder = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        val reversed = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        inOrder.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        reversed.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        inOrder.submit(2, new SecretTestEvent(2, true));
        inOrder.submit(3, new SecretTestEvent(3, false));
        reversed.submit(3, new SecretTestEvent(3, false));
        reversed.submit(2, new SecretTestEvent(2, true));

        assertFalse(inOrder.view().player(2).hasMiracleToken());
        assertEquals(snapshot(inOrder), snapshot(reversed));
        assertEquals(statuses(inOrder), statuses(reversed));
        assertEquals(Optional.of(new AwaitingDecision(PLAYER_2_SELECTS)), reversed.pendingInput());
    }

    @Test
    void aPlayerAnswersHisDecisionsOfASetInTheirOrder() {
        val again = new PlayerDecisionEvent<>(2, QueuingSecretTestEvent.class);
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY, again));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertRejected(() -> engine.submit(2, new QueuingSecretTestEvent(2)));
        engine.submit(2, new SecretTestEvent(2, false));

        assertEquals(EngineStatus.waiting(new AwaitingDecision(again)), engine.status(2));
        assertEquals(Optional.of(new AwaitingDecisions(List.of(PLAYER_3_MAY_PLAY, again))), engine.pendingInput());
    }

    @Test
    void onlyAPlayerOfTheSetCanAnswerIt() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertRejected(() -> engine.submit(1, new SecretTestEvent(1, false)));
        assertRejected(() -> engine.submit(2, new SecretTestEvent(3, false)));
        assertRejected(() -> engine.choose(2, single(new SecretTestEvent(2, false))));
    }

    // The others answer without seeing it: an answer that queued something would run before theirs.
    @Test
    void anAnswerToASetThatQueuesSomethingRollsBack() {
        engine = start(atOnce(new PlayerDecisionEvent<>(2, QueuingSecretTestEvent.class), PLAYER_3_MAY_PLAY));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertRolledBack(() -> engine.submit(2, new QueuingSecretTestEvent(2)));
    }

    @Test
    void aSetDoesntMixSecretAndOpenDecisions() {
        engine = start(atOnce(new PlayerDecisionEvent<>(2, NoOpEvent.class), PLAYER_3_MAY_PLAY));

        assertRolledBack(() -> engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH)));
    }

    @Test
    void restoreGivesTheSameGameInsideASet() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        assertRestoresTheSameGame();

        engine.submit(3, new SecretTestEvent(3, true));
        assertRestoresTheSameGame();
        val restored = GameEngine.restore(engine.journal());
        restored.submit(2, new SecretTestEvent(2, true));
        engine.submit(2, new SecretTestEvent(2, true));

        assertEquals(engine.journal().entries(), restored.journal().entries());
        assertRestoresTheSameGame();
    }

    // It is secret, so undo doesn't stop inside it: standing there would show the table who is still asked.
    @Test
    void undoGoesBackPastAWholeSet() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.submit(3, new SecretTestEvent(3, true));

        engine.undo();

        assertEquals(withTrace(beforeTheSelection, null), engine.journal().entries());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
    }

    @Test
    void aRevealNamesWhoeverTheSecretPauseStillWaitsForAndAnswersNothing() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        val asked = statuses(engine);

        engine.revealWaitedFor(1);

        assertEquals(new WaitRevealed(1, List.of(2, 3)), engine.journal().entries().getLast());
        assertEquals(asked, statuses(engine));
        assertRestoresTheSameGame();

        engine.revealWaitedFor(1);

        val entries = engine.journal().entries();
        assertEquals(List.of(new WaitRevealed(1, List.of(2, 3)), new WaitRevealed(1, List.of(2, 3))),
                entries.subList(entries.size() - 2, entries.size()));
        assertEquals(asked, statuses(engine));
        assertRestoresTheSameGame();

        engine.submit(2, new SecretTestEvent(2, false));
        engine.revealWaitedFor(null);

        assertEquals(new WaitRevealed(null, List.of(3)), engine.journal().entries().getLast());
        assertRestoresTheSameGame();
    }

    @Test
    void aRevealNamesNoBotBesideAPerson() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        engine.revealWaitedFor(1, Set.of(2));

        assertEquals(new WaitRevealed(1, List.of(3)), engine.journal().entries().getLast());

        engine.revealWaitedFor(1, Set.of(2, 3));

        assertEquals(new WaitRevealed(1, List.of(2, 3)), engine.journal().entries().getLast(), "it waits for bots alone");
    }

    @Test
    void onlyASecretPauseIsRevealed() {
        assertRejected(() -> engine.revealWaitedFor(1));

        playScript();

        assertRejected(() -> engine.revealWaitedFor(1));
    }

    @Test
    void anUndoTakesARevealBackWithItsPause() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.revealWaitedFor(1);
        engine.submit(2, new SecretTestEvent(2, false));
        engine.revealWaitedFor(1);

        engine.undo();

        assertEquals(withTrace(beforeTheSelection, null), engine.journal().entries());
    }

    // The draws come from the seed and the journal's size, which leaves the reveal out.
    @Test
    void aSeededGameGoesOnAfterARevealAsWithoutIt() {
        val script = new ScriptEvent(all(single(PLAYER_1_SELECTS), single(PLAYER_2_MAY_PLAY),
                single(new DrawSkillCardsEvent(1, Map.of(TACTICS, 2))), single(PLAYER_2_SELECTS), CYLONS_WIN));
        val silent = new GameEngine(3, 42L, script);
        val revealed = new GameEngine(3, 42L, script);
        for (val game : List.of(silent, revealed)) {
            game.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        }
        revealed.revealWaitedFor(1);

        for (val game : List.of(silent, revealed)) {
            game.submit(2, new SecretTestEvent(2, false));
        }

        assertEquals(snapshot(silent), snapshot(revealed));
        assertEquals(silent.journal().playedSize(), revealed.journal().playedSize());
    }

    @Test
    void addedTimeLeavesATraceAtAnyPauseAndAnswersNothing() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));

        engine.addTime(1, false, 30);

        assertEquals(new TimeAdded(1, false, 30), engine.journal().entries().getLast());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
        assertRestoresTheSameGame();

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.submit(3, new SecretTestEvent(3, false));
        val asked = statuses(engine);

        engine.addTime(null, true, 30);

        assertEquals(new TimeAdded(null, true, 30), engine.journal().entries().getLast());
        assertEquals(asked, statuses(engine));
        assertRestoresTheSameGame();
    }

    @Test
    void aGameThatIsOverGetsNoMoreTime() {
        playScript();

        assertRejected(() -> engine.addTime(1, false, 30));
    }

    @Test
    void aSeededGameGoesOnAfterAddedTimeAsWithoutIt() {
        val script = new ScriptEvent(all(single(PLAYER_1_SELECTS), single(new DrawSkillCardsEvent(1, Map.of(TACTICS, 2))),
                single(PLAYER_2_SELECTS), CYLONS_WIN));
        val without = new GameEngine(3, 42L, script);
        val with = new GameEngine(3, 42L, script);
        with.addTime(1, false, 30);

        for (val game : List.of(without, with)) {
            game.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        }

        assertEquals(snapshot(without), snapshot(with));
        assertEquals(without.journal().playedSize(), with.journal().playedSize());
    }

    // The clock isn't the game's: an undo goes back past the time, which stays, and its line with it.
    @Test
    void anUndoKeepsTheTimeAddedSince() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY));
        engine.addTime(null, true, 30);
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.addTime(1, false, 30);
        engine.revealWaitedFor(1);
        engine.submit(2, new SecretTestEvent(2, false));
        engine.addTime(null, true, 30);

        val kept = engine.undo(1, Set.of());

        assertEquals(beforeTheSelection.size(), kept);
        val left = List.of(new TimeAdded(1, false, 30), new TimeAdded(null, true, 30), new Undone(1));
        assertEquals(Stream.concat(beforeTheSelection.stream(), left.stream()).toList(), engine.journal().entries());
        assertWaitingFor(new AwaitingDecision(PLAYER_1_SELECTS));
        assertRestoresTheSameGame();

        // the next one takes the trace of the undo back with the input after it, but not the time before it
        engine.submit(1, new SelectCharacterEvent(1, HELENA_CAIN));
        engine.undo(1, Set.of());

        assertEquals(Stream.concat(beforeTheSelection.stream(), Stream.concat(left.stream(), Stream.of(new Undone(1)))).toList(),
                engine.journal().entries());
        assertRestoresTheSameGame();
    }

    // Player 2 spent his miracle token, so passing is all he can do: the engine passes for him, and only player 3 is
    // asked.
    @Test
    void theEngineTakesTheOnlyAnswersOfASet() {
        engine = start(atOnce(PLAYER_2_MAY_PLAY, PLAYER_3_MAY_PLAY)).takeOnlyAnswers();
        engine.submit(2, new AnytimeTestEvent(2));

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertEquals(Optional.of(new AwaitingDecisions(List.of(PLAYER_3_MAY_PLAY))), engine.pendingInput());
        assertEquals(EngineStatus.waiting(), engine.status(2));
        val entries = engine.journal().entries();
        val answer = (ScopeOpened) entries.get(entries.indexOf(new OnlyAnswerTaken(1)) + 1);
        assertEquals(List.of(1, new SecretTestEvent(2, false), 2), List.of(answer.parentId(), answer.event(), answer.actor()));
        assertRestoresTheSameGame();
    }

    private static GameEngine start(Followup script) {
        return new GameEngine(3, Randomness.seeded(42), new ScriptEvent(script));
    }

    private void playScript() {
        INPUTS.forEach(input -> input.accept(engine));
    }

    private void destroyGalactica() {
        val damage = Collections.nCopies(DAMAGE_DRAWS, new DamageGalacticaEvent()).toArray(Event[]::new);
        engine = start(all(single(PLAYER_1_SELECTS), all(damage), single(PLAYER_2_SELECTS)));
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
    }

    private List<ScopeOpened> scopesOpened() {
        return engine.journal().entries().stream()
                .filter(ScopeOpened.class::isInstance)
                .map(ScopeOpened.class::cast)
                .toList();
    }

    private static List<JournalEntry> withTrace(List<JournalEntry> entries, Integer playerNumber) {
        return Stream.concat(entries.stream(), Stream.of(new Undone(playerNumber))).toList();
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(1));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(snapshot(engine), snapshot(restored));
        assertEquals(statuses(engine), statuses(restored));
    }

    private void assertRejected(Executable input) {
        assertNothingChanges(InvalidActionException.class, input);
    }

    private FrakCallTheAdmiralException assertRolledBack(Executable input) {
        return assertNothingChanges(FrakCallTheAdmiralException.class, input);
    }

    private <T extends RuntimeException> T assertNothingChanges(Class<T> thrown, Executable input) {
        val entries = engine.journal().entries();
        val snapshot = snapshot(engine);
        val statuses = statuses(engine);

        val failure = assertThrows(thrown, input);

        assertEquals(entries, engine.journal().entries());
        assertEquals(snapshot, snapshot(engine));
        assertEquals(statuses, statuses(engine));
        return failure;
    }

    // The view is the game itself.
    private static GameSnapshot snapshot(GameEngine engine) {
        return GameSnapshot.of((Game) engine.view());
    }

    private static List<EngineStatus> statuses(GameEngine engine) {
        return IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList();
    }

    private static Set<Followup> options(Followup choice) {
        return ((OneOf) choice).options();
    }
}
