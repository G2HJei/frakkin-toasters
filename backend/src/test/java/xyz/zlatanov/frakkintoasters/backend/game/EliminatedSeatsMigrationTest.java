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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * V81 gives the eliminated players of the games of before their last character, by the journals. It runs on a schema of
 * its own, from V80.
 */
class EliminatedSeatsMigrationTest extends BackendTest {

    private static final String SCHEMA = "eliminated_seats_migration";

    @Autowired
    PostgreSQLContainer                postgres;
    @Autowired
    JournalCodec                       codec;
    @Autowired
    V60__Response_times_of_ended_games before;

    private DriverManagerDataSource scratch;
    private JdbcTemplate            scratchJdbc;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        scratchJdbc = new JdbcTemplate(scratch);
        migrate("80");
    }

    @AfterEach
    void dropTheSchema() {
        scratchJdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void theEliminatedPlayersOfOldGamesGetTheirLastCharacter() {
        // a running game left his row out, a finished one had it without a character
        val running = game();
        seat(running, 1, "KARA_STARBUCK_THRACE");
        val finished = game();
        seat(finished, 1, "KARA_STARBUCK_THRACE");
        seat(finished, 2, null);

        migrate("81");

        val expected = List.of("1 KARA_STARBUCK_THRACE false", "2 WILLIAM_ADAMA true");
        assertEquals(expected, seats(running));
        assertEquals(expected, seats(finished));
    }

    private UUID game() {
        val host = UUID.randomUUID();
        scratchJdbc.update("INSERT INTO app_user (id, name) VALUES (?, ?)", host, "Migration " + host.toString().substring(0, 8));
        val id = UUID.randomUUID();
        scratchJdbc.update("""
                INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, mode)
                VALUES (?, 'The Trial', 'RUNNING', ?, now(), now(), 'STANDARD')""", id, host);
        new JournalStore(scratchJdbc, codec).append(id, 1, EliminatedSeatsTest.eliminatesTheSecond().journal().entries(), Instant.now());
        return id;
    }

    private void seat(UUID game, int seat, String character) {
        scratchJdbc.update("INSERT INTO seat_result (game_bundle_id, player_number, character) VALUES (?, ?, ?)", game, seat, character);
    }

    private List<String> seats(UUID game) {
        return scratchJdbc.queryForList("""
                SELECT player_number || ' ' || character || ' ' || eliminated FROM seat_result
                WHERE game_bundle_id = ? ORDER BY player_number""", String.class, game);
    }

    private void migrate(String target) {
        Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration")
                .javaMigrations(before)
                .target(target)
                .load()
                .migrate();
    }
}
