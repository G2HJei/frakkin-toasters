package xyz.zlatanov.frakkintoasters.projection;

import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;

import java.time.Instant;
import java.util.List;

/**
 * A function of the journal and the viewer alone, so it can be served again after a reconnect. See
 * {@link LiveUpdateProjector} for the rules.
 */
public record LiveUpdateProjection(List<LogEntry> entries) {

    /**
     * @param journal the whole journal, which the rules need, e.g. who was President when a Quorum Card was drawn
     * @param times   when each entry of the journal was recorded, by its index: the engine keeps no clock, so whoever
     *                stores the journal tells. An entry it has no time for has none ({@code null}, or past the list's end)
     */
    public static LiveUpdateProjection of(List<JournalEntry> journal, List<Instant> times, int from, Viewer viewer) {
        return new LiveUpdateProjector(journal, times, viewer).project(from);
    }

    public static LiveUpdateProjection of(List<JournalEntry> journal, List<Instant> times, Viewer viewer) {
        return of(journal, times, 0, viewer);
    }

    public static LiveUpdateProjection of(List<JournalEntry> journal, int from, Viewer viewer) {
        return of(journal, List.of(), from, viewer);
    }

    public static LiveUpdateProjection of(List<JournalEntry> journal, Viewer viewer) {
        return of(journal, List.of(), 0, viewer);
    }

    /**
     * How many entries of the viewer's log come before each of these points of the journal: the points themselves would
     * tell him how many entries he isn't shown.
     *
     * @param points how many of the journal's entries come before each
     */
    public static List<Integer> entriesBefore(List<JournalEntry> journal, List<Integer> points, Viewer viewer) {
        return new LiveUpdateProjector(journal, List.of(), viewer).entriesBefore(points);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public sealed interface LogEntry {
    }

    /**
     * @param details   {@code null} when the fields aren't public: everyone sees the name and the actor, and the facts
     *                  tell what happened
     * @param automatic the engine answered the actor's decision with it, his only answer. Only he sees it: that it was
     *                  his only one can tell what he holds
     * @param at        when the entry that begins it was recorded, {@code null} without a time
     */
    public record ScopeLog(int scopeId, int parentId, int actor, Class<? extends Event> event, Event details,
                           List<FactProjection> facts, boolean automatic, Instant at) implements LogEntry {
    }

    /**
     * @param at when it was recorded, {@code null} without a time
     */
    public record ChoiceLog(int scopeId, int chooser, Followup option, Instant at) implements LogEntry {
    }

    /**
     * @param playerNumber the seat of whoever undid, {@code null} without one
     * @param at           when it was recorded, {@code null} without a time
     */
    public record UndoLog(Integer playerNumber, Instant at) implements LogEntry {
    }

    /**
     * @param playerNumber the seat of whoever revealed it, {@code null} without one
     * @param waitedFor    the players the secret pause waited for then
     * @param at           when it was recorded, {@code null} without a time
     */
    public record WaitRevealedLog(Integer playerNumber, List<Integer> waitedFor, Instant at) implements LogEntry {
    }

    /**
     * @param playerNumber the host's seat, {@code null} without one or for a vote
     * @param voted        whether the players voted for it, and not the host alone
     * @param at           when it was recorded, {@code null} without a time
     */
    public record TimeAddedLog(Integer playerNumber, boolean voted, int minutes, Instant at) implements LogEntry {
    }

    public sealed interface FactProjection {
    }

    public record Shown(Fact fact, List<GameProjection.ShownCards> revealed) implements FactProjection {

        public Shown(Fact fact) {
            this(fact, null);
        }
    }

    /**
     * A face down card doesn't show even the color of a Skill Card.
     *
     * @param location where a trauma token nobody sees was placed or taken from, null for any other fact
     */
    public record Hidden(Class<? extends Fact> fact,
                         Integer playerNumber,
                         Integer otherPlayerNumber,
                         DeckId deck,
                         PlayerPile pile,
                         SkillCheckPile skillCheckPile,
                         int count,
                         Location location) implements FactProjection {

        public Hidden(Class<? extends Fact> fact, Integer playerNumber, Integer otherPlayerNumber, DeckId deck,
                      PlayerPile pile, SkillCheckPile skillCheckPile, int count) {
            this(fact, playerNumber, otherPlayerNumber, deck, pile, skillCheckPile, count, null);
        }
    }
}
