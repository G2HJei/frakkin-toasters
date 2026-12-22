package xyz.zlatanov.frakkintoasters.engine.journal;

import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.List;

/**
 * A flat list of entries, so the journal is easy to serialize.
 */
public sealed interface JournalEntry {

    int scopeId();

    record ScopeOpened(int scopeId, int parentId, Event event, int actor) implements JournalEntry {
    }

    record FactRecorded(int scopeId, Fact fact) implements JournalEntry {
    }

    record ScopeClosed(int scopeId, Followup followup) implements JournalEntry {
    }

    record EventInjected(Event event) implements JournalEntry {

        @Override
        public int scopeId() {
            return Journal.ROOT_SCOPE;
        }
    }

    record ChoiceMade(int scopeId, int chooser, Followup option) implements JournalEntry {
    }

    record OnlyAnswerTaken(int scopeId) implements JournalEntry {
    }

    /**
     * The engine answered for the player, as his auto-pass toggles say or with the cards he chose ahead for a skill
     * check: the answer's scope or the choice follows. Neither a fact nor an input, and the log doesn't show it.
     */
    record AutoPassed(int scopeId) implements JournalEntry {
    }

    /**
     * An undo's trace for the log, at the pause it went back to. It is neither a fact nor an input.
     *
     * @param playerNumber the seat of whoever undid, {@code null} without one (a sandbox)
     */
    record Undone(Integer playerNumber) implements JournalEntry {

        @Override
        public int scopeId() {
            return Journal.ROOT_SCOPE;
        }
    }

    /**
     * The host told the table whom a secret pause waits for. A trace for the log, as {@link Undone}.
     *
     * @param playerNumber the seat of whoever revealed it, {@code null} without one
     * @param waitedFor    the players who still had to answer then
     */
    record WaitRevealed(Integer playerNumber, List<Integer> waitedFor) implements JournalEntry {

        @Override
        public int scopeId() {
            return Journal.ROOT_SCOPE;
        }
    }

    /**
     * Every seat of a live game was given more time. A trace for the log, as {@link Undone}, but an undo keeps it: the
     * clock isn't the game's, so the time stays.
     *
     * @param playerNumber the host's seat, {@code null} without one or for a vote
     * @param voted        whether the players voted for it, and not the host alone
     */
    record TimeAdded(Integer playerNumber, boolean voted, int minutes) implements JournalEntry {

        @Override
        public int scopeId() {
            return Journal.ROOT_SCOPE;
        }
    }
}
