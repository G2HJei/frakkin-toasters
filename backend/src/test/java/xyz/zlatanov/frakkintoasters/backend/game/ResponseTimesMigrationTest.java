package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

/**
 * V60 fills the table V59 made for the games that ended before it. It runs on a schema of its own, from V59, with games
 * whose first player answered after five hours and whose second after two more.
 */
class ResponseTimesMigrationTest extends BackendTest {

    private static final String  SCHEMA = "response_times_migration";
    private static final Instant START  = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired
    PostgreSQLContainer                postgres;
    @Autowired
    JournalCodec                       codec;
    @Autowired
    V60__Response_times_of_ended_games migration;

    private DriverManagerDataSource scratch;
    private JdbcTemplate            scratchJdbc;
    private UUID                    adama;
    private UUID                    roslin;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        scratchJdbc = new JdbcTemplate(scratch);
        migrate("59");
        adama = user("Migration Adama");
        roslin = user("Migration Roslin");
    }

    @AfterEach
    void dropTheSchema() {
        scratchJdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void theEndedGamesByEmailGetTheirResponses() {
        val game = game("STANDARD", "PBEM", false, "WON", 76);
        val untimed = game("STANDARD", "PBEM", false, "WON", 76);
        scratchJdbc.update("UPDATE journal_entry SET recorded_at = NULL WHERE game_bundle_id = ? AND recorded_at = ?::timestamptz",
                untimed, START.toString());

        migrate("60");

        assertEquals(List.of("Migration Adama 1 18000", "Migration Roslin 1 7200"), responses(game));
        assertEquals(List.of("Migration Roslin 1 7200"), responses(untimed), "nobody knows since when Adama was asked");
    }

    @Test
    void theOtherGamesGetNone() {
        val others = List.of(
                game("STANDARD", "LIVE", false, "WON", 76),
                game("STANDARD", "PBEM", true, "WON", 76),
                game("SANDBOX", "PBEM", false, "WON", 76),
                game("STANDARD", "PBEM", false, "ABANDONED", 76),
                game("STANDARD", "PBEM", false, "WON", 52));

        migrate("60");

        others.forEach(game -> assertEquals(List.of(), responses(game)));
    }

    @Test
    void aGameThatCantBeReadOrHasItsTimesIsLeftAlone() {
        val broken = game("STANDARD", "PBEM", false, "WON", 76);
        scratchJdbc.update("UPDATE journal_entry SET entry = '{\"kind\": \"Gone\"}' WHERE game_bundle_id = ? AND sequence = 2", broken);
        val counted = game("STANDARD", "PBEM", false, "WON", 76);
        scratchJdbc.update("INSERT INTO response_time VALUES (?, ?, 3, 60)", counted, adama);
        val game = game("STANDARD", "PBEM", false, "WON", 76);

        migrate("60");

        assertEquals(List.of(), responses(broken));
        assertEquals(List.of("Migration Adama 3 60"), responses(counted));
        assertEquals(2, responses(game).size());
    }

    // Spring hands Flyway the bean, or a deploy would skip it.
    @Test
    void theApplicationRunsItAtItsStart() {
        assertEquals(List.of("response times of ended games true"), jdbc.sql("""
                        SELECT lower(description) || ' ' || success FROM flyway_schema_history WHERE version = '60'""")
                .query(String.class)
                .list());
    }

    private UUID user(String name) {
        val id = UUID.randomUUID();
        scratchJdbc.update("INSERT INTO app_user (id, name) VALUES (?, ?)", id, name);
        return id;
    }

    private UUID game(String mode, String pace, boolean practice, String endReason, int format) {
        val id = UUID.randomUUID();
        scratchJdbc.update("""
                INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, mode, pace, practice, end_reason,
                                         format_version)
                VALUES (?, 'Ended', 'FINISHED', ?, now(), now(), ?, ?, ?, ?, ?)""", id, adama, mode, pace, practice, endReason, format);
        val holders = List.of(adama, roslin);
        for (int seat = 1; seat <= 2; seat++) {
            scratchJdbc.update("INSERT INTO seat_holder (game_bundle_id, player_number, user_id, since) VALUES (?, ?, ?, ?::timestamptz)",
                    id, seat, holders.get(seat - 1), START.toString());
        }
        val store = new JournalStore(scratchJdbc, codec);
        val engine = TestEngines.start(3, 1L, new ScriptEvent(all(single(new PlayerDecisionEvent<>(1, NoOpEvent.class)),
                single(new PlayerDecisionEvent<>(2, NoOpEvent.class)), single(new CylonsWinEvent()))));
        int stored = 0;
        for (int player = 0; player <= 2; player++) {
            if (player > 0) {
                engine.submit(player, new NoOpEvent(player));
            }
            val entries = engine.journal().entries();
            store.append(id, stored + 1, entries.subList(stored, entries.size()),
                    START.plus(Duration.ofHours(List.of(0, 5, 7).get(player))));
            stored = entries.size();
        }
        return id;
    }

    private List<String> responses(UUID game) {
        return scratchJdbc.queryForList("""
                SELECT u.name || ' ' || t.responses || ' ' || t.waited_seconds
                FROM response_time t JOIN app_user u ON u.id = t.user_id
                WHERE t.game_bundle_id = ? ORDER BY u.name""", String.class, game);
    }

    private void migrate(String target) {
        Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration")
                .javaMigrations(migration)
                .target(target)
                .load()
                .migrate();
    }
}
