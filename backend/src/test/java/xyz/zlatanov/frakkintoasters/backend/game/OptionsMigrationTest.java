package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.CharacterBanned;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.BanCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.ResourceModifiers;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

/**
 * V61 moves the games of format 76, which all had the Personal Goals and the Final Five, to the format with options, and
 * V63 those of format 78, whose players banned until none was to spare, to a number of bans each. V68 and V69 let
 * the started games of format 82 go on waiting for interrupt cards, and an open lobby not, V70 stops the running ones
 * from waiting, and V71 has their windows open again for what is left. V84 keeps of the player who starts as a Cylon
 * whether he is the host in the first seat. V85 ends the bans in turn of a game in the middle of them. They run on a
 * schema of their own, from V60.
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

    @Test
    void aStartedGameGoesOnWaitingForInterruptCardsAndAnOpenLobbyDoesnt() {
        migrate("67");
        val lobby = bundle("LOBBY", null);
        val game = bundle("RUNNING", 82);
        scratchJdbc.update("UPDATE game_bundle SET options = '{\"finalFive\": true}'");
        val began = GameOptions.builder().finalFive(true).build();
        val store = new JournalStore(scratchJdbc, codec);
        store.append(game, 1, GameEngine.start(3, 1L, ObjectiveCard.KOBOL, began).journal().entries(), Instant.now());

        migrate("69");

        assertEquals(began, bundles().find(lobby).orElseThrow().options());
        val waits = began.toBuilder().waitForInterrupts(true).build();
        val bundle = bundles().find(game).orElseThrow();
        assertEquals(waits, bundle.options());
        assertEquals(84, bundle.formatVersion());
        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, waits), store.load(game).journal().facts().getFirst());
    }

    @Test
    void aGameOfFormat83WithInstantInterruptCardsKeepsThem() {
        migrate("68");
        val lobby = bundle("LOBBY", null);
        val game = bundle("RUNNING", 83);
        scratchJdbc.update("UPDATE game_bundle SET options = '{\"instantInterrupts\": true}' WHERE id = ?", game);
        val store = new JournalStore(scratchJdbc, codec);
        store.append(game, 1, GameEngine.start(3, 1L).journal().entries(), Instant.now());
        assertEquals(1, scratchJdbc.update("UPDATE journal_entry "
                + "SET entry = jsonb_set(entry, '{fact,options}', '{\"instantInterrupts\": true}') "
                + "WHERE entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted'"));

        migrate("69");

        assertEquals(GameOptions.DEFAULT, bundles().find(game).orElseThrow().options());
        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL), store.load(game).journal().facts().getFirst());
        assertEquals(GameOptions.builder().waitForInterrupts(true).build(), bundles().find(lobby).orElseThrow().options(),
                "its host had turned them off");
    }

    @Test
    void aRunningGameStopsWaitingForInterruptCardsAndAFinishedOneKeepsWhatItWasPlayedWith() {
        migrate("69");
        val waits = GameOptions.builder().finalFive(true).waitForInterrupts(true).build();
        val running = bundle("RUNNING", 84);
        val finished = bundle("FINISHED", 84);
        val store = new JournalStore(scratchJdbc, codec);
        for (val game : List.of(running, finished)) {
            scratchJdbc.update("UPDATE game_bundle SET options = '{\"finalFive\": true, \"waitForInterrupts\": true}' WHERE id = ?", game);
            store.append(game, 1, GameEngine.start(3, 1L, ObjectiveCard.KOBOL, waits).journal().entries(), Instant.now());
        }

        migrate("70");

        val instant = GameOptions.builder().finalFive(true).build();
        assertEquals(instant, bundles().find(running).orElseThrow().options());
        assertEquals(85, bundles().find(running).orElseThrow().formatVersion());
        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, instant), store.load(running).journal().facts().getFirst());
        assertEquals(waits, bundles().find(finished).orElseThrow().options());
        assertEquals(new GameStarted(3, ObjectiveCard.KOBOL, waits), store.load(finished).journal().facts().getFirst());
    }

    // Player 2's card has resolved, and the window opened again after it: in format 85 for the abilities alone.
    @Test
    void aGameOfFormat85OpensItsInterruptWindowsAgain() {
        migrate("70");
        val game = bundle("RUNNING", 85);
        val planning = new SkillCard(3, SkillCardType.STRATEGIC_PLANNING);
        val engine = TestEngines.start(3, Randomness.seeded(42), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, Character.WILLIAM_ADAMA), new SelectCharacterEvent(2, Character.LAURA_ROSLIN),
                        new SelectCharacterEvent(3, Character.KARA_STARBUCK_THRACE)),
                single(new GiveSkillCardEvent(2, planning)),
                single(new KeepTabsOnVisitorFailEvent()),
                one(new NoOpEvent(1), new CylonsWinEvent()))));
        engine.submit(2, PlayInterruptCardEvent.play(2, planning));
        val store = new JournalStore(scratchJdbc, codec);
        store.append(game, 1, engine.journal().entries(), Instant.now());
        // as format 85 wrote it
        assertEquals(2, scratchJdbc.update("UPDATE journal_entry SET entry = replace(entry::text, "
                + "'\"ReopenInterruptWindowEvent\"', '\"OpenRollAbilityWindowEvent\"')::jsonb "
                + "WHERE entry::text LIKE '%\"ReopenInterruptWindowEvent\"%'"), "queued, then run");
        assertEquals(2, scratchJdbc.update("UPDATE journal_entry SET entry = replace(entry::text, "
                + "'\"kind\": \"CloseInterruptWindowEvent\"', '\"kind\": \"CloseInterruptWindowEvent\", \"abilitiesNext\": true')::jsonb "
                + "WHERE entry::text LIKE '%\"CloseInterruptWindowEvent\"%'"), "queued, then run");

        migrate("71");

        assertEquals(engine.journal().entries(), store.load(game).journal().entries());
        assertEquals(86, bundles().find(game).orElseThrow().formatVersion());
    }

    @Test
    void theHostInTheFirstSeatGoesOnStartingAsACylonAndNobodyElseDoes() {
        migrate("83");
        val store = new JournalStore(scratchJdbc, codec);
        val lobbies = List.of(bundle("LOBBY", null), bundle("LOBBY", null));
        val running = List.of(bundle("RUNNING", 89), bundle("RUNNING", 89));
        for (int seat = 1; seat <= 2; seat++) {
            for (val game : List.of(lobbies.get(seat - 1), running.get(seat - 1))) {
                scratchJdbc.update("INSERT INTO participant (game_bundle_id, user_id, player_number, last_seen_at, starting_cylon) "
                        + "VALUES (?, ?, ?, now(), true)", game, host, seat);
            }
            store.append(running.get(seat - 1), 1, GameEngine.start(3, 1L, ObjectiveCard.KOBOL).journal().entries(), Instant.now());
            assertEquals(1, scratchJdbc.update("UPDATE journal_entry SET entry = jsonb_set(entry, '{fact,options}', ?::jsonb) "
                            + "WHERE entry -> 'fact' ->> 'kind' = 'GameFact.GameStarted' AND game_bundle_id = ?",
                    "{\"startingCylon\": " + seat + "}", running.get(seat - 1)));
        }

        migrate("84");

        val starts = GameOptions.builder().startAsCylon(true).build();
        val expected = List.of(starts, GameOptions.DEFAULT);
        assertEquals(expected, lobbies.stream().map(game -> bundles().find(game).orElseThrow().options()).toList());
        assertEquals(expected, running.stream().map(game -> bundles().find(game).orElseThrow().options()).toList());
        assertEquals(expected.stream().map(options -> new GameStarted(3, ObjectiveCard.KOBOL, options)).toList(),
                running.stream().map(game -> store.load(game).journal().facts().getFirst()).toList());
        assertEquals(90, bundles().find(running.getFirst()).orElseThrow().formatVersion());
    }

    // Before anyone banned, after 2 bans with a third asked for, and with the last one made.
    @ParameterizedTest
    @CsvSource({"0, true", "2, true", "3, false"})
    void aGameThatBansInTurnGoesOnWithTheBansMadeSoFar(int made, boolean asksForMore) {
        migrate("84");
        val game = bundle("RUNNING", 90);
        val engine = GameEngine.start(3, 1L);
        val first = engine.view().turn().currentPlayerNumber();
        val bans = List.of(Character.CAVIL, Character.SAUL_TIGH, Character.TOM_ZAREK).subList(0, made);
        val store = new JournalStore(scratchJdbc, codec);
        store.append(game, 1, withBansInTurn(engine.journal().entries(), first, bans, asksForMore), Instant.now());
        val waitsFor = asksForMore ? (first - 1 + made) % 3 + 1 : first;
        scratchJdbc.update("UPDATE game_bundle SET waiting_for_player_numbers = ARRAY [?::int] WHERE id = ?", waitsFor, game);
        scratchJdbc.update("INSERT INTO participant (game_bundle_id, user_id, player_number, last_seen_at, notified_to_move) "
                + "VALUES (?, ?, ?, now(), true)", game, host, waitsFor);

        migrate("85");

        val restored = GameEngine.restore(store.load(game).journal());
        assertEquals(bans, restored.view().playerBans());
        assertEquals(Optional.of(new PendingInput.AwaitingDecision(new PlayerDecisionEvent<>(first, SelectCharacterEvent.class))),
                restored.pendingInput());
        assertEquals(List.of(first), bundles().find(game).orElseThrow().waitingForPlayerNumbers());
        assertEquals(waitsFor == first, scratchJdbc.queryForObject("SELECT notified_to_move FROM participant WHERE game_bundle_id = ?",
                Boolean.class, game), "he is told once it is his move again");
        assertEquals(91, bundles().find(game).orElseThrow().formatVersion());
    }

    // As format 90 wrote them: the start queues the first ban after the Destiny deck, and each ban the next.
    private static List<JournalEntry> withBansInTurn(List<JournalEntry> started, int first, List<Character> bans, boolean asksForMore) {
        val entries = new ArrayList<>(started);
        val start = entries.stream().filter(ScopeClosed.class::isInstance).map(ScopeClosed.class::cast).findFirst().orElseThrow();
        val steps = new ArrayList<>(((Followup.AllOf) start.followup()).followups());
        steps.add(1, single(new PlayerDecisionEvent<>(first, BanCharacterEvent.class)));
        entries.set(entries.indexOf(start), new ScopeClosed(start.scopeId(), new Followup.AllOf(steps)));
        var asking = start.scopeId();
        var scope = entries.stream().filter(ScopeClosed.class::isInstance).mapToInt(entry -> ((ScopeClosed) entry).scopeId()).max().orElseThrow();
        for (int ban = 0; ban < bans.size(); ban++) {
            val player = (first - 1 + ban) % 3 + 1;
            entries.add(new ScopeOpened(++scope, asking, new BanCharacterEvent(player, bans.get(ban)), player));
            entries.add(new FactRecorded(scope, new CharacterBanned(player, bans.get(ban))));
            entries.add(new ScopeClosed(scope, ban < bans.size() - 1 || asksForMore
                    ? single(new PlayerDecisionEvent<>(player % 3 + 1, BanCharacterEvent.class))
                    : Followup.NONE));
            asking = scope;
        }
        return entries;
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
