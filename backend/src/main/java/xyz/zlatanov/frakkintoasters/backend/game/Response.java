package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.AgendaReplayer;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * One time the game came to a seat, until it went on without it. The decisions a seat answers in a row are one response,
 * or the quick ones of a turn would hide how long the others waited for its first.
 */
record Response(int seat, Instant asked, Instant answered) {

    /**
     * What an undo took back is in no journal, so the wait begins again with the undo.
     *
     * @param times when each entry was stored, by its index: {@code null} for those from before the times were, whose
     *              waits count for nothing
     */
    static List<Response> of(Journal journal, List<Instant> times) {
        val entries = journal.entries();
        val responses = new ArrayList<Response>();
        val askedSince = new HashMap<Integer, Instant>();
        val answered = new HashSet<Integer>();
        for (val pause : AgendaReplayer.pauses(journal)) {
            val reached = times.get(pause.index() - 1);
            // The engine answers for a seat without a pause, unless its toggles changed at one: that came later.
            if (!pause.byEngine() || reached != null && times.get(pause.index()).isAfter(reached)) {
                if (entries.get(pause.index() - 1) instanceof Undone) {
                    askedSince.clear();
                }
                answered.removeAll(pause.asked());
                answered.forEach(seat -> add(responses, seat, askedSince.remove(seat), reached));
                answered.clear();
                for (val seat : pause.asked()) {
                    // not putIfAbsent, which would take a later time in place of an unknown one
                    if (!askedSince.containsKey(seat)) {
                        askedSince.put(seat, reached);
                    }
                }
            }
            if (pause.answerer() != null) {
                answered.add(pause.answerer());
            }
        }
        answered.forEach(seat -> add(responses, seat, askedSince.remove(seat), times.getLast()));
        return responses;
    }

    // null where the engine answered all of it, or nobody knows since when he was asked
    private static void add(List<Response> responses, int seat, Instant asked, Instant answered) {
        if (asked != null) {
            responses.add(new Response(seat, asked, answered));
        }
    }
}
