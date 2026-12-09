package xyz.zlatanov.frakkintoasters.backend.game;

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
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

/**
 * V19 gives every user the recommended auto-pass defaults. It runs on a schema of its own, from the version before it,
 * so the application's schema keeps its rows.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class AutoPassMigrationTest {

    private static final String SCHEMA = "auto_pass_migration";

    @Autowired
    PostgreSQLContainer postgres;

    private DriverManagerDataSource scratch;
    private JdbcTemplate jdbc;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        jdbc = new JdbcTemplate(scratch);
        flyway("18").migrate();
    }

    @AfterEach
    void dropTheSchema() {
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void everyUserGetsTheRecommendedDefaultsAndTheGamesKeepTheirOwn() {
        val own = new PassModes(Map.of(PassToggles.card(STRATEGIC_PLANNING), PassMode.PASS));
        val adama = user("Adama", PassModes.NONE);
        val roslin = user("Roslin", own);
        val game = bundle(roslin);
        jdbc.update("INSERT INTO participant (game_bundle_id, user_id, player_number, auto_pass) VALUES (?, ?, 1, ?::jsonb)",
                game, roslin, PassSettings.write(own));

        flyway(null).migrate();

        assertEquals(PassModes.RECOMMENDED, PassSettings.read(json("SELECT auto_pass::text FROM app_user WHERE id = ?", adama)));
        assertEquals(PassModes.RECOMMENDED, PassSettings.read(json("SELECT auto_pass::text FROM app_user WHERE id = ?", roslin)));
        // nor a toggle that a read would drop
        assertEquals(PassModes.RECOMMENDED.modes().size(), jdbc.queryForObject(
                "SELECT count(*) FROM jsonb_object_keys((SELECT auto_pass FROM app_user WHERE id = ?))", Integer.class, adama));
        assertEquals(own, PassSettings.read(json("SELECT auto_pass::text FROM participant WHERE game_bundle_id = ?", game)));
    }

    private Flyway flyway(String target) {
        val configuration = Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration");
        return (target == null ? configuration : configuration.target(target)).load();
    }

    private UUID user(String name, PassModes defaults) {
        val id = UUID.randomUUID();
        jdbc.update("INSERT INTO app_user (id, name, auto_pass) VALUES (?, ?, ?::jsonb)", id, name, PassSettings.write(defaults));
        return id;
    }

    private UUID bundle(UUID host) {
        val id = UUID.randomUUID();
        val now = Timestamp.from(Instant.now());
        jdbc.update("""
                        INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at)
                        VALUES (?, 'Game', 'LOBBY', ?, ?, ?)""",
                id, host, now, now);
        return id;
    }

    private String json(String query, UUID id) {
        return jdbc.queryForObject(query, String.class, id);
    }
}
