package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The primary key (game, sequence) refuses a second writer.
 */
@Repository
@RequiredArgsConstructor
public class JournalStore {

    private final JdbcTemplate jdbc;
    private final JournalCodec codec;

    /**
     * @param times when each entry was recorded, by its index in the journal: {@code null} for the entries stored before
     *              their times were (V13)
     */
    public record Stored(Journal journal, List<Instant> times) {
    }

    public void append(UUID gameBundleId, int firstSequence, List<JournalEntry> entries, Instant recordedAt) {
        val rows = new ArrayList<Object[]>();
        for (int i = 0; i < entries.size(); i++) {
            rows.add(new Object[]{gameBundleId, firstSequence + i, codec.encode(entries.get(i)), Timestamp.from(recordedAt)});
        }
        jdbc.batchUpdate("INSERT INTO journal_entry (game_bundle_id, sequence, entry, recorded_at) VALUES (?, ?, ?::jsonb, ?)",
                rows);
    }

    public Stored load(UUID gameBundleId) {
        val entries = new ArrayList<JournalEntry>();
        val times = new ArrayList<Instant>();
        jdbc.query("SELECT entry, recorded_at FROM journal_entry WHERE game_bundle_id = ? ORDER BY sequence",
                row -> {
                    entries.add(codec.decode(row.getString("entry")));
                    val recordedAt = row.getTimestamp("recorded_at");
                    times.add(recordedAt == null ? null : recordedAt.toInstant());
                },
                gameBundleId);
        return new Stored(new Journal(entries), times);
    }

    public List<String> loadJson(UUID gameBundleId) {
        return jdbc.queryForList("SELECT entry::text FROM journal_entry WHERE game_bundle_id = ? ORDER BY sequence",
                String.class, gameBundleId);
    }

    public void truncate(UUID gameBundleId, int lastSequence) {
        jdbc.update("DELETE FROM journal_entry WHERE game_bundle_id = ? AND sequence > ?", gameBundleId, lastSequence);
    }
}
