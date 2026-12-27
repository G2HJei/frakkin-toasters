package xyz.zlatanov.frakkintoasters.backend.housekeeping;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.ChatLine;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.notes.PlayerNotes;
import xyz.zlatanov.frakkintoasters.backend.problem.ProblemReports;
import xyz.zlatanov.frakkintoasters.backend.sandbox.Sandboxes;
import xyz.zlatanov.frakkintoasters.backend.statistics.StatisticsStore;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// The sweep runs over the whole shared database, but only lobbies two days old, running games seven days without a
// move and sandboxes finished or a day without a move are its business, and the tests make none they still need. So does
// the start's cleanup, whose games of an older format only the tests that make them need, and only before it runs.
class CleanupTest extends BackendTest {

    @Autowired
    Cleanup        cleanup;
    @Autowired
    Lobby          lobby;
    @Autowired
    Sandboxes      sandboxes;
    @Autowired
    GameBundles    bundles;
    @Autowired
    GameSessions   sessions;
    @Autowired
    ProblemReports problems;
    @Autowired
    PlayerNotes    notes;
    @Autowired
    Chat           chat;
    @Autowired
    StatisticsStore statistics;

    @Test
    void aLobbyThatDidntStartWithinTwoDaysGoesWithEverythingInIt() {
        val adama = createUser("Adama");
        val old = lobby.host(adama, "Old").id();
        lobby.join(old, createUser("Roslin"), Role.PLAYER);
        lobby.join(old, createUser("Baltar"), Role.OBSERVER);
        val cavil = createUser("Cavil");
        lobby.join(old, cavil, Role.PLAYER);
        lobby.kick(old, adama, cavil, true);
        val canceled = lobby.host(adama, "Canceled").id();
        lobby.cancel(canceled, adama);
        val fresh = lobby.host(adama, "Fresh").id();
        val started = startedGame(adama);
        for (val game : new UUID[]{old, canceled, started}) {
            age(game, Duration.ofHours(49));
        }
        moved(started);

        cleanup.sweep();

        assertTrue(bundles.find(old).isEmpty());
        assertEquals(0, rows("participant", old));
        assertEquals(0, rows("game_ban", old));
        assertTrue(bundles.find(canceled).isEmpty());
        assertTrue(bundles.find(fresh).isPresent());
        assertTrue(bundles.find(started).isPresent());
    }

    @Test
    void anOpenLobbyWithLessThanADayLeftIsWarnedInItsChatOnce() {
        val adama = createUser("Adama");
        val expiring = lobby.host(adama, "Expiring").id();
        chat.post(expiring, adama, "Anyone?");
        val canceled = lobby.host(adama, "Canceled").id();
        lobby.cancel(canceled, adama);
        val fresh = lobby.host(adama, "Fresh").id();
        val started = startedGame(adama);
        for (val game : new UUID[]{expiring, canceled, started}) {
            age(game, Duration.ofHours(25));
        }
        moved(started);
        age(fresh, Duration.ofHours(23));

        cleanup.sweep();
        cleanup.sweep();

        val log = chat.history(expiring);
        val lines = log.messages();
        assertEquals(List.of(false, true), lines.stream().map(ChatLine::admin).toList());
        val warning = lines.getLast();
        assertNull(warning.userId());
        assertNull(warning.playerNumber());
        // the page names the site's own line: only the user's is in the log's names
        assertEquals(java.util.Set.of(lines.getFirst().userId()), log.names().keySet());
        assertEquals("This lobby will be deleted in less than 23 hours if its game hasn't started by then.", warning.text());
        for (val game : new UUID[]{canceled, fresh, started}) {
            assertEquals(List.of(), adminLines(game));
        }
    }

    @Test
    void theWarningRoundsTheTimeLeftUp() {
        assertEquals("This lobby will be deleted in less than 24 hours if its game hasn't started by then.",
                Cleanup.lobbyWarning(Duration.ofHours(23).plusMinutes(55)));
        assertEquals("This lobby will be deleted in less than 24 hours if its game hasn't started by then.",
                Cleanup.lobbyWarning(Duration.ofHours(23).plusSeconds(30)));
        assertEquals("This lobby will be deleted in less than 1 hour if its game hasn't started by then.",
                Cleanup.lobbyWarning(Duration.ofMinutes(30)));
        assertEquals("This lobby will be deleted in less than 1 hour if its game hasn't started by then.",
                Cleanup.lobbyWarning(Duration.ofMinutes(-5)));
        assertEquals("This game will be deleted in less than 24 hours if no move is made by then.",
                Cleanup.gameWarning(Duration.ofHours(23).plusMinutes(55)));
        assertEquals("This game will be deleted in less than 1 hour if no move is made by then.",
                Cleanup.gameWarning(Duration.ofMinutes(30)));
    }

    @Test
    void aRunningGameWithoutAMoveForSevenDaysGoesWithEverythingInItAProblemReportToo() {
        val adama = createUser("Adama");
        val resting = startedGame(adama);
        chat.post(resting, adama, "Your move, Madam President");
        notes.save(resting, adama, "She never answers");
        val reported = startedGame(adama);
        problems.report(reported, adama, "The table froze");
        val moved = startedGame(adama);
        val finished = startedGame(adama);
        won(finished);
        for (val game : new UUID[]{resting, reported, moved, finished}) {
            age(game, Duration.ofDays(7).plusHours(1));
        }
        age(moved, Duration.ofDays(7).plusHours(1), Duration.ofDays(7).minusHours(1));

        cleanup.sweep();

        assertTrue(bundles.find(resting).isEmpty());
        for (val table : List.of("journal_entry", "participant", "seat_holder", "chat_message", "seat_result",
                "player_notes")) {
            assertEquals(0, rows(table, resting), table);
        }
        assertTrue(bundles.find(reported).isEmpty());
        assertEquals(0, rows("problem_report", reported));
        assertTrue(bundles.find(moved).isPresent());
        // a history keeps it
        assertTrue(bundles.find(finished).isPresent());
    }

    @Test
    void aRunningGameThatIsDeletedCountsOnlyForWhoLeftItBefore() {
        val adama = createUser("Adama");
        val resting = startedGame(adama);
        val left = lobby.room(resting).players().stream().map(Participant::userId).filter(user -> !user.equals(adama)).findFirst()
                .orElseThrow();
        lobby.kick(resting, adama, left, false);
        age(resting, Duration.ofDays(7).plusHours(1));

        cleanup.sweep();

        assertTrue(bundles.find(resting).isEmpty());
        assertEquals("{\"left\":1,\"play\":{},\"site\":{},\"table\":{},\"results\":{}}",
                statistics.ofUser(left).at("/objectives/KOBOL/regular").toString());
        assertEquals("{}", statistics.ofUser(adama).toString());
    }

    @Test
    void aRunningGameWithLessThanADayLeftIsWarnedInItsChatOnceAndAgainAfterAMove() {
        val adama = createUser("Adama");
        val game = lobby.host(adama, "Slow").id();
        passes(game, Duration.ofHours(25));
        cleanup.sweep();
        lobby.join(game, createUser("Roslin"), Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        lobby.start(game, adama);
        val fresh = startedGame(adama);
        passes(fresh, Duration.ofDays(6).minusHours(1));
        // the lobby's warning came before the start
        passes(game, Duration.ofDays(6).plusHours(1));

        cleanup.sweep();
        cleanup.sweep();

        val lobbyWarning = "This lobby will be deleted in less than 23 hours if its game hasn't started by then.";
        val gameWarning = "This game will be deleted in less than 23 hours if no move is made by then.";
        assertEquals(List.of(lobbyWarning, gameWarning), adminLines(game));
        assertEquals(List.of(), adminLines(fresh));

        moved(game);
        // a sweep that read the game before the move warns it after the move: not the warning of the time since
        chat.announce(game, gameWarning);
        passes(game, Duration.ofDays(6).plusHours(1));
        cleanup.sweep();
        cleanup.sweep();

        assertEquals(List.of(lobbyWarning, gameWarning, gameWarning, gameWarning), adminLines(game));
        assertTrue(bundles.find(game).isPresent());
    }

    @Test
    void theGameWhoseRematchWasDeletedOffersANewOne() {
        val adama = createUser("Adama");
        val game = startedGame(adama);
        won(game);
        val rematch = lobby.rematch(game, adama).id();
        age(rematch, Duration.ofHours(49));

        cleanup.sweep();

        assertTrue(bundles.find(rematch).isEmpty());
        assertNull(bundles.find(game).orElseThrow().rematchId());
        lobby.rematch(game, adama);
    }

    @Test
    void aSandboxGoesOnceFinishedOrAfterADayWithoutAMoveUnlessSomeoneReportedAProblemFromIt() {
        val user = createUser("Sandbox");
        val resting = sandboxes.start(user, 3, 1L, null);
        val finished = sandboxes.start(user, 3, 2L, null);
        val fresh = sandboxes.start(user, 4, 3L, null);
        val reported = sandboxes.start(user, 3, 4L, null);
        problems.report(reported, user, "The table froze");
        age(resting, Duration.ofHours(25));
        age(reported, Duration.ofHours(25));
        jdbc.sql("UPDATE game_bundle SET status = 'FINISHED' WHERE id = :id").param("id", finished).update();

        cleanup.sweep();

        assertTrue(bundles.find(resting).isEmpty());
        assertEquals(0, rows("journal_entry", resting));
        assertTrue(bundles.find(finished).isEmpty());
        assertTrue(bundles.find(fresh).isPresent());
        assertTrue(bundles.find(reported).isPresent());
    }

    @Test
    void theStartAbandonsTheRunningGamesOfAnOlderFormatOnlyAndKeepsTheLobbies() {
        val adama = createUser("Adama");
        val currentLobby = lobby.host(adama, "Current lobby").id();
        // as the previous version creates one, while it runs again after a deploy that failed
        val olderLobby = lobby.host(adama, "Older lobby").id();
        val olderRunning = startedGame(adama);
        val current = startedGame(adama);
        // what a deploy that failed leaves to the previous version it starts again
        val newer = startedGame(adama);
        format(olderLobby, -1);
        format(olderRunning, -1);
        format(newer, 1);

        cleanup.retireOlderFormats();

        assertTrue(bundles.find(olderRunning).isEmpty());
        assertEquals(GameStatus.RUNNING, bundles.find(current).orElseThrow().status());
        assertEquals(GameStatus.RUNNING, bundles.find(newer).orElseThrow().status());
        assertEquals(GameStatus.LOBBY, bundles.find(currentLobby).orElseThrow().status());
        assertTrue(lobby.room(olderLobby).openable());
        lobby.join(olderLobby, createUser("Roslin"), Role.PLAYER);
        lobby.join(olderLobby, createUser("Starbuck"), Role.PLAYER);
        lobby.start(olderLobby, adama);
        assertEquals(JournalCodec.FORMAT_VERSION, bundles.find(olderLobby).orElseThrow().formatVersion());
    }

    private void format(UUID game, int by) {
        jdbc.sql("UPDATE game_bundle SET format_version = :version WHERE id = :id")
                .param("version", JournalCodec.FORMAT_VERSION + by)
                .param("id", game)
                .update();
        // as after a restart
        sessions.evict(game);
    }

    private UUID startedGame(UUID host) {
        val game = lobby.host(host, "Started").id();
        lobby.join(game, createUser("Roslin"), Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        lobby.start(game, host);
        return game;
    }

    private void age(UUID game, Duration by) {
        age(game, by, by);
    }

    private void age(UUID game, Duration created, Duration moved) {
        jdbc.sql("UPDATE game_bundle SET created_at = :created, updated_at = :moved WHERE id = :id")
                .param("created", Timestamp.from(Instant.now().minus(created)))
                .param("moved", Timestamp.from(Instant.now().minus(moved)))
                .param("id", game)
                .update();
    }

    // as a move does
    private void moved(UUID game) {
        jdbc.sql("UPDATE game_bundle SET updated_at = :now WHERE id = :id")
                .param("now", Timestamp.from(Instant.now()))
                .param("id", game)
                .update();
    }

    // as if that long went by since: the game's times and its chat's go back
    private void passes(UUID game, Duration by) {
        jdbc.sql("""
                        UPDATE game_bundle SET created_at = created_at - make_interval(secs => :by),
                                               updated_at = updated_at - make_interval(secs => :by)
                        WHERE id = :id""")
                .param("by", by.toSeconds())
                .param("id", game)
                .update();
        jdbc.sql("UPDATE chat_message SET created_at = created_at - make_interval(secs => :by) WHERE game_bundle_id = :id")
                .param("by", by.toSeconds())
                .param("id", game)
                .update();
    }

    private List<String> adminLines(UUID game) {
        return chat.history(game).messages().stream().filter(ChatLine::admin).map(ChatLine::text).toList();
    }

    private long rows(String table, UUID game) {
        return jdbc.sql("SELECT count(*) FROM " + table + " WHERE game_bundle_id = :id")
                .param("id", game)
                .query(Long.class)
                .single();
    }
}
