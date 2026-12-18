package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * V48 splits the one flag of who was told: whom the game asks was told of his move, anyone else of the cards he could
 * choose ahead. It runs on a schema of its own, from the version before it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class NotifiedAheadMigrationTest {

    private static final String SCHEMA = "notified_ahead_migration";

    @Autowired
    PostgreSQLContainer postgres;

    private DriverManagerDataSource scratch;
    private JdbcTemplate            jdbc;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        jdbc = new JdbcTemplate(scratch);
        migrate("47");
    }

    @AfterEach
    void dropTheSchema() {
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void whoIsNotAskedWasToldOfTheCardsAhead() {
        val users = List.of(user("Migration Adama"), user("Migration Roslin"), user("Migration Starbuck"));
        val game = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, waiting_for_player_numbers)
                VALUES (?, 'Game', 'RUNNING', ?, now(), now(), '{1}')""", game, users.getFirst());
        for (int seat = 1; seat <= 3; seat++) {
            jdbc.update("""
                    INSERT INTO participant (game_bundle_id, user_id, player_number, auto_pass, notified_to_move)
                    VALUES (?, ?, ?, '{}', ?)""", game, users.get(seat - 1), seat, seat < 3);
        }

        migrate("48");

        assertEquals(List.of("1 true false", "2 false true", "3 false false"), jdbc.queryForList("""
                SELECT player_number || ' ' || notified_to_move || ' ' || notified_ahead FROM participant
                ORDER BY player_number""", String.class));
    }

    private UUID user(String name) {
        val id = UUID.randomUUID();
        jdbc.update("INSERT INTO app_user (id, name, auto_pass) VALUES (?, ?, '{}')", id, name);
        return id;
    }

    private void migrate(String target) {
        Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration")
                .target(target)
                .load()
                .migrate();
    }
}
