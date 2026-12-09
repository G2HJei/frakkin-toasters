package xyz.zlatanov.frakkintoasters.backend.journal;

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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.JournalStore;
import xyz.zlatanov.frakkintoasters.backend.sandbox.RegressionJournals;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.state.Game;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A format that only adds types carries its stored games over with a migration (V17 for format 54). The migration runs
 * on a schema of its own, from the version before it, so the application's schema keeps its rows.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class FormatMigrationTest {

    private static final String SCHEMA = "format_migration";

    @Autowired
    PostgreSQLContainer postgres;
    @Autowired
    JournalCodec codec;

    private DriverManagerDataSource scratch;
    private JdbcTemplate jdbc;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        jdbc = new JdbcTemplate(scratch);
        flyway("16").migrate();
    }

    @AfterEach
    void dropTheSchema() {
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void theGamesOfFormat53MoveToFormat54() {
        val user = UUID.randomUUID();
        jdbc.update("INSERT INTO app_user (id, name) VALUES (?, 'Adama')", user);
        val running = bundle(user, "RUNNING", 53);
        val finished = bundle(user, "FINISHED", 53);
        val lobby = bundle(user, "LOBBY", null);
        val older = bundle(user, "RUNNING", 52);
        val played = RegressionJournals.engine("scripted-turns.json");
        new JournalStore(jdbc, codec).append(running, 1, played.journal().entries(), Instant.now());

        flyway(null).migrate();

        assertEquals(54, JournalCodec.FORMAT_VERSION);
        assertEquals(54, formatVersion(running));
        assertEquals(54, formatVersion(finished));
        assertNull(formatVersion(lobby));
        assertEquals(52, formatVersion(older));
        val bundles = new GameBundles(JdbcClient.create(scratch));
        assertTrue(bundles.find(running).orElseThrow().openable());
        assertFalse(bundles.find(older).orElseThrow().openable());
        val restored = GameEngine.restore(new JournalStore(jdbc, codec).load(running).journal());
        assertEquals(GameSnapshot.of((Game) played.view()), GameSnapshot.of((Game) restored.view()));
    }

    private Flyway flyway(String target) {
        val configuration = Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration");
        return (target == null ? configuration : configuration.target(target)).load();
    }

    private UUID bundle(UUID host, String status, Integer formatVersion) {
        val id = UUID.randomUUID();
        val now = Timestamp.from(Instant.now());
        jdbc.update("""
                        INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, format_version,
                                                 started_at)
                        VALUES (?, 'Game', ?, ?, ?, ?, ?, ?)""",
                id, status, host, now, now, formatVersion, "LOBBY".equals(status) ? null : now);
        return id;
    }

    private Integer formatVersion(UUID id) {
        return jdbc.queryForObject("SELECT format_version FROM game_bundle WHERE id = ?", Integer.class, id);
    }
}
