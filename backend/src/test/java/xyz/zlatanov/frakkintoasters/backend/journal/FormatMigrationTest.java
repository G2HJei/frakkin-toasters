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
import tools.jackson.databind.node.ObjectNode;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.JournalStore;
import xyz.zlatanov.frakkintoasters.backend.sandbox.RegressionJournals;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.state.Game;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A format change carries its stored games over with a migration: V17 for format 54, which only adds types, and V20
 * for format 55, which moves an interrupt card answer's card into its list. The migrations run on a schema of their
 * own, from the version before them, so the application's schema keeps its rows.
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
    private UUID user;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        jdbc = new JdbcTemplate(scratch);
        flyway("16").migrate();
        user = UUID.randomUUID();
        jdbc.update("INSERT INTO app_user (id, name) VALUES (?, 'Adama')", user);
    }

    @AfterEach
    void dropTheSchema() {
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void theGamesOfFormats53And54MoveToFormat55() {
        val running53 = bundle("RUNNING", 53);
        val running54 = bundle("RUNNING", 54);
        val finished = bundle("FINISHED", 54);
        val lobby = bundle("LOBBY", null);
        val older = bundle("RUNNING", 52);
        val scripted = RegressionJournals.engine("scripted-turns.json");
        new JournalStore(jdbc, codec).append(running53, 1, scripted.journal().entries(), Instant.now());
        // a "Strategic Planning" played into the window, as format 54 wrote it
        val window = RegressionJournals.engine("set-interrupt-window.json");
        storeInFormat54(running54, window.journal().entries());

        flyway(null).migrate();

        assertEquals(55, JournalCodec.FORMAT_VERSION);
        assertEquals(55, formatVersion(running53));
        assertEquals(55, formatVersion(running54));
        assertEquals(55, formatVersion(finished));
        assertNull(formatVersion(lobby));
        assertEquals(52, formatVersion(older));
        val bundles = new GameBundles(JdbcClient.create(scratch));
        assertTrue(bundles.find(running53).orElseThrow().openable());
        assertTrue(bundles.find(running54).orElseThrow().openable());
        assertFalse(bundles.find(older).orElseThrow().openable());
        assertSameGame(scripted, running53);
        assertSameGame(window, running54);
    }

    // The codec leaves a null card out, but a pass with one is a pass too.
    @Test
    void aPassOfFormat54PlaysNoCard() {
        val running = bundle("RUNNING", 54);
        jdbc.update("INSERT INTO journal_entry (game_bundle_id, sequence, entry) VALUES (?, 1, ?::jsonb)", running, """
                {"kind":"ScopeOpened","scopeId":1,"parentId":0,"actor":2,
                 "event":{"kind":"PlayInterruptCardEvent","playerNumber":2,"card":null,"calculationsModifier":null}}""");

        flyway(null).migrate();

        // the scope alone is no journal, so the row is read as it is
        assertEquals(List.of(new ScopeOpened(1, 0, PlayInterruptCardEvent.pass(2), 2)),
                new JournalStore(jdbc, codec).loadJson(running).stream().map(codec::decode).toList());
    }

    private void storeInFormat54(UUID bundle, List<JournalEntry> entries) {
        var played = 0;
        for (int i = 0; i < entries.size(); i++) {
            val json = (ObjectNode) codec.toJson(entries.get(i));
            if (json.get("event") instanceof ObjectNode event && "PlayInterruptCardEvent".equals(event.path("kind").asString())) {
                val cards = event.remove("cards");
                event.set("card", cards.get(0));
                played++;
            }
            jdbc.update("INSERT INTO journal_entry (game_bundle_id, sequence, entry) VALUES (?, ?, ?::jsonb)", bundle, i + 1,
                    JournalCodec.stringify(json));
        }
        assertEquals(1, played);
    }

    private void assertSameGame(GameEngine played, UUID bundle) {
        val restored = GameEngine.restore(new JournalStore(jdbc, codec).load(bundle).journal());
        assertEquals(GameSnapshot.of((Game) played.view()), GameSnapshot.of((Game) restored.view()));
    }

    private Flyway flyway(String target) {
        val configuration = Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration");
        return (target == null ? configuration : configuration.target(target)).load();
    }

    private UUID bundle(String status, Integer formatVersion) {
        val id = UUID.randomUUID();
        val now = Timestamp.from(Instant.now());
        jdbc.update("""
                        INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, format_version,
                                                 started_at)
                        VALUES (?, 'Game', ?, ?, ?, ?, ?, ?)""",
                id, status, user, now, now, formatVersion, "LOBBY".equals(status) ? null : now);
        return id;
    }

    private Integer formatVersion(UUID id) {
        return jdbc.queryForObject("SELECT format_version FROM game_bundle WHERE id = ?", Integer.class, id);
    }
}
