package xyz.zlatanov.frakkintoasters.projection;

import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;

import java.util.List;

/**
 * The game as one viewer saw it partway through an update, so the table can show each line of the log with the game it
 * tells. Like the log, a function of the journal and the viewer alone. See {@link InterimProjector} for where an update
 * is cut.
 *
 * @param entry   the index of the update's entry it stands in
 * @param facts   how many facts of that entry have happened
 * @param changed the names of the components of {@code game} that differ from the game before it. An empty one would
 *                otherwise look like one that didn't change
 * @param game    holds only the changed components, the others are empty, and never what the viewer is asked or may do
 */
public record InterimProjection(int entry, int facts, List<String> changed, GameProjection game) {

    /**
     * @param update the viewer's log of the journal from {@code from} on
     * @return the games inside the update. The one it ends with isn't among them: that is the next {@link GameProjection}
     */
    public static List<InterimProjection> of(List<JournalEntry> journal, int from, Viewer viewer, LiveUpdateProjection update) {
        return new InterimProjector(journal, from, viewer).project(update);
    }
}
