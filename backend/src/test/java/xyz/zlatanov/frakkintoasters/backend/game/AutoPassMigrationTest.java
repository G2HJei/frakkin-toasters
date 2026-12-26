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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassToggles.TIEBREAK_POLICY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

/**
 * V46 adds the recommended toggles of the rolls with toggles of their own (PassToggles.OWN_ROLLS) to every user's
 * defaults, a bot's included, and to the bots' seats; V47 to every seat of a game not finished. V67 gives every user
 * and every seat the tiebreak policy "Keep first". They run on a schema of their own, from the version before them, so
 * the application's schema keeps its rows.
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
    private JdbcTemplate            jdbc;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        jdbc = new JdbcTemplate(scratch);
        flyway("45").migrate();
    }

    @AfterEach
    void dropTheSchema() {
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void everyUserAndEverySeatOfAGameNotFinishedPassTheRollsWithTogglesOfTheirOwn() {
        val recommended = recommendedBeforeTheTiebreakPolicy();
        val before = new PassModes(recommended.modes().entrySet().stream()
                .filter(toggle -> !ownRoll(toggle.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
        val own = new PassModes(Map.of(PassToggles.card(STRATEGIC_PLANNING), PassMode.PASS));
        val adama = user("Migration Adama", before);
        val roslin = user("Migration Roslin", own);
        val bot = jdbc.queryForObject("SELECT id FROM app_user WHERE bot = 'STEADY' ORDER BY name LIMIT 1", UUID.class);
        val lobby = bundle(roslin, "LOBBY");
        seat(lobby, roslin, 1, own);
        seat(lobby, bot, 2, before);
        val running = bundle(adama, "RUNNING");
        seat(running, adama, 1, before);
        seat(running, roslin, 2, own);
        val finished = bundle(adama, "FINISHED");
        seat(finished, adama, 1, before);
        seat(finished, bot, 2, before);

        flyway("46").migrate();

        val ownAndNew = new PassModes(withOwnRolls(own));
        assertEquals(16, ownAndNew.modes().size() - own.modes().size());
        assertEquals(recommended, defaults(adama));
        assertEquals(ownAndNew, defaults(roslin));
        assertEquals(recommended, defaults(bot));
        // a bot's seats play by its user's, a finished game's too
        assertEquals(recommended, seatOf(lobby, bot));
        assertEquals(recommended, seatOf(finished, bot));
        assertEquals(own, seatOf(running, roslin));

        flyway("47").migrate();

        assertEquals(ownAndNew, seatOf(lobby, roslin));
        assertEquals(recommended, seatOf(lobby, bot));
        assertEquals(recommended, seatOf(running, adama));
        assertEquals(ownAndNew, seatOf(running, roslin));
        assertEquals(before, seatOf(finished, adama));
    }

    @Test
    void everyUserAndEverySeatKeepTheFirstOfTiedInterruptCards() {
        flyway("66").migrate();
        val recommended = recommendedBeforeTheTiebreakPolicy();
        val own = new PassModes(Map.of(PassToggles.card(STRATEGIC_PLANNING), PassMode.PASS));
        val adama = user("Migration Adama", recommended);
        val roslin = user("Migration Roslin", PassModes.NONE);
        val bot = jdbc.queryForObject("SELECT id FROM app_user WHERE bot = 'STEADY' ORDER BY name LIMIT 1", UUID.class);
        val running = bundle(adama, "RUNNING");
        seat(running, adama, 1, own);
        seat(running, roslin, 2, PassModes.NONE);
        seat(running, bot, 3, recommended);
        val lobby = bundle(roslin, "LOBBY");
        seat(lobby, roslin, 1, own);

        flyway("67").migrate();

        val keepFirst = new PassModes(Map.of(TIEBREAK_POLICY, PassMode.KEEP_FIRST));
        val ownAndKeepFirst = new PassModes(Map.of(PassToggles.card(STRATEGIC_PLANNING), PassMode.PASS,
                TIEBREAK_POLICY, PassMode.KEEP_FIRST));
        assertEquals(PassModes.RECOMMENDED, defaults(adama));
        assertEquals(keepFirst, defaults(roslin));
        assertEquals(PassModes.RECOMMENDED, defaults(bot));
        assertEquals(ownAndKeepFirst, seatOf(running, adama));
        assertEquals(keepFirst, seatOf(running, roslin));
        assertEquals(PassModes.RECOMMENDED, seatOf(running, bot));
        assertEquals(ownAndKeepFirst, seatOf(lobby, roslin));
    }

    private static PassModes recommendedBeforeTheTiebreakPolicy() {
        return new PassModes(PassModes.RECOMMENDED.modes().entrySet().stream()
                .filter(toggle -> !TIEBREAK_POLICY.equals(toggle.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    // the toggles with the recommended ones of the rolls with toggles of their own
    private static Map<String, PassMode> withOwnRolls(PassModes modes) {
        val with = new HashMap<>(modes.modes());
        PassModes.RECOMMENDED.modes().forEach((toggle, mode) -> {
            if (ownRoll(toggle)) {
                with.put(toggle, mode);
            }
        });
        return with;
    }

    private static boolean ownRoll(String toggle) {
        return PassToggles.OWN_ROLLS.stream().map(PassToggles::rolledBy).anyMatch(toggle::endsWith);
    }

    private Flyway flyway(String target) {
        return Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }

    private UUID user(String name, PassModes defaults) {
        val id = UUID.randomUUID();
        jdbc.update("INSERT INTO app_user (id, name, auto_pass) VALUES (?, ?, ?::jsonb)", id, name, PassSettings.write(defaults));
        return id;
    }

    private UUID bundle(UUID host, String status) {
        val id = UUID.randomUUID();
        val now = Timestamp.from(Instant.now());
        jdbc.update("""
                        INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at)
                        VALUES (?, 'Game', ?, ?, ?, ?)""",
                id, status, host, now, now);
        return id;
    }

    private void seat(UUID game, UUID user, int playerNumber, PassModes modes) {
        jdbc.update("INSERT INTO participant (game_bundle_id, user_id, player_number, auto_pass) VALUES (?, ?, ?, ?::jsonb)",
                game, user, playerNumber, PassSettings.write(modes));
    }

    private PassModes defaults(UUID user) {
        return PassSettings.read(jdbc.queryForObject("SELECT auto_pass::text FROM app_user WHERE id = ?", String.class, user));
    }

    private PassModes seatOf(UUID game, UUID user) {
        return PassSettings.read(jdbc.queryForObject(
                "SELECT auto_pass::text FROM participant WHERE game_bundle_id = ? AND user_id = ?", String.class, game, user));
    }
}
