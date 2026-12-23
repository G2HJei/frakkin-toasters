package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * V61 moves the games of format 76, which all had the Personal Goals and the Final Five, to the format with options, and
 * V63 those of format 78, whose players banned until none was to spare, to a number of bans each. They run on a schema of
 * their own, from V60.
 */
class OptionsMigrationTest extends BackendTest {

    private static final String SCHEMA    = "options_migration";
    private static final String FORMAT_78 = "{\"playersBanCharacters\": true, \"resources\": {\"fuel\": 4, \"morale\": -2}}";

    @Autowired
    PostgreSQLContainer                postgres;
    @Autowired
    JournalCodec                       codec;
    @Autowired
    V60__Response_times_of_ended_games before;

    private DriverManagerDataSource scratch;
    private JdbcTemplate            scratchJdbc;
    private UUID                    host;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        scratchJdbc = new JdbcTemplate(scratch);
        migrate("60");
        host = UUID.randomUUID();
        scratchJdbc.update("INSERT INTO app_user (id, name) VALUES (?, 'Migration Adama')", host);
    }

    @AfterEach
    void dropTheSchema() {
        scratchJdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void aStartedGameKeepsItsPersonalGoalsAndFinalFive() {
        val game = bundle("RUNNING", 76);
        val engine = GameEngine.start(3, 1L, ObjectiveCard.EARTH, TestEngines.ALL_LOYALTY_CARDS);
        val store = new JournalStore(scratchJdbc, codec);
        store.append(game, 1, engine.journal().entries(), Instant.now());
        assertEquals(1, scratchJdbc.update("UPDATE journal_entry SET entry = entry #- '{fact,options}' "
                + "WHERE entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'")); // as format 76 wrote it

        migrate("61");

        val journal = store.load(game).journal();
        assertEquals(new GameStarted(3, ObjectiveCard.EARTH, TestEngines.ALL_LOYALTY_CARDS), journal.facts().getFirst());
        assertEquals(engine.journal().entries(), journal.entries());
        val bundle = bundles().find(game).orElseThrow();
        assertEquals(TestEngines.ALL_LOYALTY_CARDS, bundle.options());
        assertEquals(77, bundle.formatVersion());
    }

    @Test
    void anOpenLobbyGetsTheDefaults() {
        val lobby = bundle("LOBBY", null);

        migrate("61");

        assertEquals(GameOptions.DEFAULT, bundles().find(lobby).orElseThrow().options());
    }

    // No version reads the games of before format 53 any more, and none of the later ones was left behind.
    @Test
    void aGameOfAnOldFormatKeepsIt() {
        val game = bundle("FINISHED", 52);

        migrate("61");

        assertEquals(52, bundles().find(game).orElseThrow().formatVersion());
    }

    @Test
    void aStartedGamesPlayersBanOnAndItsRematchTakesTheNewLimits() {
        migrate("62");
        val game = bundle("RUNNING", 78);
        val began = GameOptions.builder().bansPerPlayer(1).resources(new ResourceModifiers(3, 0, -2, 0)).build();
        val store = new JournalStore(scratchJdbc, codec);
        store.append(game, 1, GameEngine.start(3, 1L, ObjectiveCard.KOBOL, began).journal().entries(), Instant.now());
        assertEquals(1, scratchJdbc.update("UPDATE journal_entry "
                + "SET entry = jsonb_set(entry, '{fact,options}', '" + FORMAT_78 + "') "
                + "WHERE entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'"));
        scratchJdbc.update("UPDATE game_bundle SET options = '" + FORMAT_78 + "' WHERE id = ?", game);

        migrate("63");

        val resources = new ResourceModifiers(4, 0, -2, 0);
        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, GameOptions.builder().bansPerPlayer(8).resources(resources).build()),
                store.load(game).journal().facts().getFirst());
        val bundle = bundles().find(game).orElseThrow();
        assertEquals(GameOptions.builder().bansPerPlayer(5).resources(new ResourceModifiers(3, 0, -2, 0)).build(), bundle.options());
        assertEquals(79, bundle.formatVersion());
    }

    @Test
    void aLobbyWithoutBansOrResourcesKeepsItsOptions() {
        migrate("62");
        val lobby = bundle("LOBBY", null);
        scratchJdbc.update("UPDATE game_bundle SET options = '{\"finalFive\": true, \"resources\": {}}' WHERE id = ?", lobby);

        migrate("63");

        assertEquals(GameOptions.builder().finalFive(true).build(), bundles().find(lobby).orElseThrow().options());
    }

    private GameBundles bundles() {
        return new GameBundles(JdbcClient.create(scratch), codec);
    }

    private UUID bundle(String status, Integer format) {
        val id = UUID.randomUUID();
        scratchJdbc.update("""
                INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, format_version)
                VALUES (?, 'Before the options', ?, ?, now(), now(), ?)""", id, status, host, format);
        return id;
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
