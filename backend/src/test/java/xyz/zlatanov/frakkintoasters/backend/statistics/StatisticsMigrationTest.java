package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.val;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.migration.JavaMigration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.JournalStore;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * V74 counts the games that ended before it, and V75 deletes the abandoned ones. They run on a schema of its own, from V73, with games in which Roslin takes the
 * first seat over from Adama after an hour, goes to "Sickbay" there, and the Cylons win.
 */
class StatisticsMigrationTest extends BackendTest {

    private static final String  SCHEMA = "statistics_migration";
    private static final Instant START  = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired
    PostgreSQLContainer postgres;
    @Autowired
    JournalCodec        codec;
    @Autowired
    List<JavaMigration> migrations;

    private DriverManagerDataSource scratch;
    private JdbcTemplate            scratchJdbc;
    private UUID                    adama;
    private UUID                    roslin;

    @BeforeEach
    void migrateToTheVersionBefore() {
        scratch = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        scratch.setSchema(SCHEMA);
        scratchJdbc = new JdbcTemplate(scratch);
        migrate("73");
        adama = user("Migration Adama");
        roslin = user("Migration Roslin");
    }

    @AfterEach
    void dropTheSchema() {
        scratchJdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    @Test
    void theEndedGamesCountForWhoHeldTheSeats() {
        game("STANDARD", false, "WON", 87);
        game("STANDARD", false, "WON", 87);
        game("STANDARD", true, "WON", 87);
        game("STANDARD", false, "ABANDONED", 80);
        game("SANDBOX", false, null, 87);

        migrate("74");

        val left = of(adama).objectives().get(KOBOL);
        assertEquals(3, left.regular().left(), "the abandoned one too");
        assertEquals(0, left.regular().table().games());
        assertEquals(Map.of(WILLIAM_ADAMA, 2), left.regular().play().characters());
        assertEquals(0, left.regular().play().sentToSickbay());
        assertEquals(1, left.sandboxes());
        val taken = of(roslin).objectives().get(KOBOL);
        assertEquals(2, taken.regular().table().games());
        assertEquals(2, taken.regular().seatsFilled());
        assertEquals(0, taken.regular().left());
        assertEquals(2, taken.regular().play().sentToSickbay());
        assertEquals(1, taken.practice().table().games());
        val site = site().objectives().get(KOBOL);
        assertEquals(2, site.regular().table().games());
        assertEquals(3, site.regular().left());
        assertEquals(1, site.practice().table().games());
        assertEquals(1, site.sandboxes());
    }

    @Test
    void aGameThatCantBeReadIsLeftOut() {
        val broken = game("STANDARD", false, "WON", 87);
        scratchJdbc.update("UPDATE journal_entry SET entry = '{\"kind\": \"Gone\"}' WHERE game_bundle_id = ? AND sequence = 2", broken);
        game("STANDARD", false, "WON", 52);
        game("STANDARD", false, "WON", 87);

        migrate("74");

        assertEquals(1, of(roslin).objectives().get(KOBOL).regular().table().games());
        assertEquals(1, site().objectives().get(KOBOL).regular().table().games());
    }

    @Test
    void theAbandonedGamesGoButForTheReportedOnes() {
        val won = game("STANDARD", false, "WON", 87);
        val abandoned = game("STANDARD", false, "ABANDONED", 80);
        val reported = game("STANDARD", false, "ABANDONED", 87);
        val sandbox = game("SANDBOX", false, "ABANDONED", 87);
        scratchJdbc.update("UPDATE game_bundle SET rematch_id = ? WHERE id = ?", abandoned, won);
        scratchJdbc.update("INSERT INTO problem_report (game_bundle_id, user_id, sequence, text, created_at) VALUES (?, ?, 1, 'It froze', now())",
                reported, adama);

        migrate("75");

        assertEquals(Set.of(won, reported, sandbox),
                Set.copyOf(scratchJdbc.queryForList("SELECT id FROM game_bundle", UUID.class)));
        for (val table : List.of("journal_entry", "seat_holder")) {
            assertEquals(3, scratchJdbc.queryForObject("SELECT count(DISTINCT game_bundle_id) FROM " + table, Integer.class), table);
        }
        assertNull(scratchJdbc.queryForObject("SELECT rematch_id FROM game_bundle WHERE id = ?", UUID.class, won));
        assertEquals(3, of(adama).objectives().get(KOBOL).regular().left());
    }

    @Test
    void withoutGamesThereIsNothingToCount() {
        migrate("74");

        assertEquals(Statistics.NONE, of(adama));
        assertEquals(Statistics.NONE, site());
    }

    // Spring hands Flyway the bean, or a deploy would skip it.
    @Test
    void theApplicationRunsItAtItsStart() {
        assertEquals(List.of("statistics of ended games true"), jdbc.sql("""
                        SELECT lower(description) || ' ' || success FROM flyway_schema_history WHERE version = '74'""")
                .query(String.class)
                .list());
    }

    private UUID user(String name) {
        val id = UUID.randomUUID();
        scratchJdbc.update("INSERT INTO app_user (id, name) VALUES (?, ?)", id, name);
        return id;
    }

    private UUID game(String mode, boolean practice, String endReason, int format) {
        val id = UUID.randomUUID();
        scratchJdbc.update("""
                INSERT INTO game_bundle (id, name, status, host_user_id, created_at, updated_at, mode, practice, end_reason,
                                         format_version)
                VALUES (?, 'Ended', ?, ?, now(), now(), ?, ?, ?, ?)""", id, endReason == null ? "RUNNING" : "FINISHED", adama,
                mode, practice, endReason, format);
        val hour = START.plusSeconds(3600);
        scratchJdbc.update("""
                INSERT INTO seat_holder (game_bundle_id, player_number, user_id, since, until, reason)
                VALUES (?, 1, ?, ?::timestamptz, ?::timestamptz, 'LEFT')""", id, adama, START.toString(), hour.toString());
        scratchJdbc.update("INSERT INTO seat_holder (game_bundle_id, player_number, user_id, since) VALUES (?, 1, ?, ?::timestamptz)",
                id, roslin, hour.plusSeconds(60).toString());
        val store = new JournalStore(scratchJdbc, codec);
        val engine = TestEngines.start(3, 1L, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), all(new SendToSickbayEvent(1), new CylonsWinEvent()))));
        val begun = engine.journal().entries().size();
        store.append(id, 1, engine.journal().entries(), START);
        engine.submit(1, new NoOpEvent(1));
        store.append(id, begun + 1, engine.journal().entries().subList(begun, engine.journal().size()), hour.plusSeconds(120));
        return id;
    }

    private Statistics of(UUID user) {
        return read(new StatisticsStore(JdbcClient.create(scratch), codec).ofUser(user));
    }

    private Statistics site() {
        return read(new StatisticsStore(JdbcClient.create(scratch), codec).ofSite());
    }

    private Statistics read(JsonNode json) {
        return (Statistics) codec.values().read(json, Statistics.class);
    }

    private void migrate(String target) {
        Flyway.configure()
                .dataSource(scratch)
                .schemas(SCHEMA)
                .locations("classpath:db/migration")
                .javaMigrations(migrations.toArray(JavaMigration[]::new))
                .target(target)
                .load()
                .migrate();
    }
}
