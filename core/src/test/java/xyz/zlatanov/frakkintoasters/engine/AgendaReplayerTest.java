package xyz.zlatanov.frakkintoasters.engine;

import java.util.List;
import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.Agenda.Frame;
import xyz.zlatanov.frakkintoasters.engine.AgendaReplayer.Pause;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.TimeAdded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameEnded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.TurnStarted;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.engine.journal.Journal.ROOT_SCOPE;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;

class AgendaReplayerTest {

    private final Journal journal = new Journal();

    @Test
    void replayMakesTheMovesOfTheRunLoop() {
        val decision = single(new PlayerDecisionEvent<>(1, NoOpEvent.class));
        val choice = one(event(3), decision);
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE); // pushed before the journal started
        journal.record(new TurnStarted(1));
        journal.closeScope(all(event(2), choice));
        journal.openScope(new NoOpEvent(2), 2, first);
        journal.closeScope(NONE);
        assertEquals(Optional.of(new Frame(choice, first)), AgendaReplayer.replay(journal).top());

        journal.recordChoice(first, 1, decision);
        assertEquals(Optional.of(new Frame(decision, first)), AgendaReplayer.replay(journal).top());

        journal.openScope(new NoOpEvent(1), 1, first); // the answer to the decision, which ends the game
        journal.record(new GameEnded(CYLONS, List.of()));
        journal.closeScope(NONE);
        assertTrue(AgendaReplayer.replay(journal).isEmpty());
    }

    @Test
    void aJournalCantRunOutOfEventsBeforeTheGameEnds() {
        journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void theFirstEventHasNoParent() {
        journal.openScope(new NoOpEvent(1), 1, 5);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void nothingRunsAfterTheAgendaIsEmpty() {
        journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(NONE);
        journal.openScope(new NoOpEvent(2), 1, ROOT_SCOPE);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void onlyTheEventOnTopRuns() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(event(2), event(3)));
        journal.openScope(new NoOpEvent(3), 1, first);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void anEventRunsUnderTheScopeThatQueuedIt() {
        journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(event(2));
        journal.openScope(new NoOpEvent(2), 1, ROOT_SCOPE);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void anAnswerHasToFitTheDecision() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)));
        journal.openScope(new NoOpEvent(1), 1, first);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void onlyAnOptionOfTheChoiceOnTopCanBeChosen() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(one(event(2), event(3)));
        journal.recordChoice(first, 1, event(4));
        assertDoesntFit();
    }

    @Test
    void aJournalHasToEndAtAPause() {
        journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(event(2));
        assertDoesntFit();
    }

    @Test
    void theEndOfTheGameClearsTheAgenda() {
        endTheGameWithEvent3Pending();
        assertTrue(AgendaReplayer.replay(journal).isEmpty());
    }

    @Test
    void nothingRunsAfterTheGameEnded() {
        endTheGameWithEvent3Pending();
        journal.openScope(new NoOpEvent(3), 1, ROOT_SCOPE);
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    @Test
    void aJournalCantEndInsideAScope() {
        journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        assertDoesntFit();
    }

    @Test
    void anAnswerToASetTakesItsPlayersFirstDecisionOutOfIt() {
        val card = new PlayerDecisionEvent<>(2, SecretTestEvent.class);
        val ability = new PlayerDecisionEvent<>(2, QueuingSecretTestEvent.class);
        val other = new PlayerDecisionEvent<>(3, SecretTestEvent.class);
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(single(new SimultaneousDecisionsEvent(List.of(card, other, ability))));
        journal.openScope(new SecretTestEvent(2, false), 2, first);
        journal.closeScope(NONE);

        val set = single(new SimultaneousDecisionsEvent(List.of(other, ability)));
        assertEquals(Optional.of(new Frame(set, first)), AgendaReplayer.replay(journal).top());
    }

    // Player 2's first decision takes a SecretTestEvent, and player 4 has none in the set.
    @Test
    void anAnswerToASetHasToFitItsPlayersFirstDecision() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(single(new SimultaneousDecisionsEvent(List.of(
                new PlayerDecisionEvent<>(2, SecretTestEvent.class), new PlayerDecisionEvent<>(2, QueuingSecretTestEvent.class),
                new PlayerDecisionEvent<>(3, SecretTestEvent.class)))));
        val journalAtTheSet = new Journal(journal.entries());

        journal.openScope(new QueuingSecretTestEvent(2), 2, first);
        journal.closeScope(NONE);
        assertDoesntFit();
        journalAtTheSet.openScope(new SecretTestEvent(4, false), 4, first);
        journalAtTheSet.closeScope(NONE);
        assertThrows(IllegalArgumentException.class, () -> AgendaReplayer.replay(journalAtTheSet));
    }

    // The mark comes before the choice the engine made, which is no input, as before a decision's answer.
    @Test
    void anAutoPassMarksTheChoiceOrTheAnswerThatFollows() {
        val decision = single(new PlayerDecisionEvent<>(1, NoOpEvent.class));
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(one(event(2), event(3)), decision, event(4), decision));
        journal.recordAutoPass(first);
        journal.recordChoice(first, 1, event(2));
        journal.openScope(new NoOpEvent(2), 1, first);
        journal.closeScope(NONE);
        journal.recordAutoPass(first);
        journal.openScope(new NoOpEvent(1), 1, first);
        journal.closeScope(NONE);
        journal.openScope(new NoOpEvent(4), 1, first);
        journal.closeScope(NONE);

        val replay = AgendaReplayer.replayWithInputs(journal);

        assertEquals(Optional.of(new Frame(decision, first)), replay.agenda().top());
        assertEquals(List.of(), replay.inputStarts());
    }

    @Test
    void anAutoPassAnswersOnlyThePauseOnTop() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(event(2), one(event(3), event(4))));
        journal.recordAutoPass(first);
        assertDoesntFit();
    }

    @Test
    void aJournalCantEndBeforeThePassRan() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(one(event(2), event(3)));
        journal.recordAutoPass(first);
        assertDoesntFit();
    }

    @Test
    void addedTimeIsNoInputAndMovesNothing() {
        val decision = single(new PlayerDecisionEvent<>(1, NoOpEvent.class));
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(decision, decision));
        journal.recordTimeAdded(new TimeAdded(1, false, 30));
        journal.openScope(new NoOpEvent(1), 1, first);
        journal.closeScope(NONE);
        journal.recordTimeAdded(new TimeAdded(null, true, 30));

        val replay = AgendaReplayer.replayWithInputs(journal);

        assertEquals(Optional.of(new Frame(decision, first)), replay.agenda().top());
        assertEquals(List.of(3), replay.inputStarts());
    }

    @Test
    void timeIsAddedOnlyAtAPause() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(one(event(2), event(3)));
        journal.recordAutoPass(first);
        journal.recordTimeAdded(new TimeAdded(1, false, 30));
        journal.recordChoice(first, 1, event(2));
        journal.openScope(new NoOpEvent(2), 1, first);
        journal.record(new GameEnded(CYLONS, List.of()));
        journal.closeScope(NONE);
        assertDoesntFit();
    }

    // The choice names nobody, so whom it asks comes from the answer, also where an event runs ahead of it.
    @Test
    void thePausesSayWhomTheGameAskedAndWhoAnswered() {
        val set = single(new SimultaneousDecisionsEvent(List.of(new PlayerDecisionEvent<>(2, SecretTestEvent.class),
                new PlayerDecisionEvent<>(3, SecretTestEvent.class))));
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(one(event(2), NONE), set, single(new PlayerDecisionEvent<>(1, NoOpEvent.class))));
        journal.recordInjection(new NoOpEvent(3));
        journal.openScope(new NoOpEvent(3), 3, ROOT_SCOPE);
        journal.closeScope(NONE);
        journal.recordChoice(first, 4, NONE);
        journal.openScope(new SecretTestEvent(3, false), 3, first);
        journal.closeScope(NONE);
        journal.recordWaitRevealed(1, List.of(2));
        journal.recordAutoPass(first);
        journal.openScope(new SecretTestEvent(2, false), 2, first);
        journal.closeScope(NONE);

        assertEquals(List.of(
                new Pause(2, List.of(4), null, false),
                new Pause(5, List.of(4), 4, false),
                new Pause(6, List.of(2, 3), 3, false),
                new Pause(8, List.of(2), null, false),
                new Pause(9, List.of(2), 2, true)), AgendaReplayer.pauses(journal));
    }

    private void endTheGameWithEvent3Pending() {
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(event(2), event(3)));
        journal.openScope(new NoOpEvent(2), 1, first);
        journal.record(new GameEnded(CYLONS, List.of()));
        journal.closeScope(NONE);
    }

    private void assertDoesntFit() {
        assertThrows(IllegalArgumentException.class, () -> AgendaReplayer.replay(journal));
    }

    private static Followup event(int n) {
        return single(new NoOpEvent(n));
    }
}
