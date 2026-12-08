package xyz.zlatanov.frakkintoasters.backend.housekeeping;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.ChatLine;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.problem.ProblemReports;
import xyz.zlatanov.frakkintoasters.backend.sandbox.Sandboxes;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

// The sweep runs over the whole shared database, but only lobbies two days old and sandboxes finished or a day without
// a move are its business, and the tests make none they still need. So does the start's cleanup, whose games of an
// older format only the tests that make them need, and only before it runs.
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
    Chat           chat;

    @Test
    void aLobbyThatDidntStartWithinTwoDaysGoesWithEverythingInIt() {
        val adama = createUser("Adama");
        val old = lobby.host(adama, "Old").id();
        lobby.join(old, createUser("Roslin"), Role.PLAYER);
        lobby.join(old, createUser("Baltar"), Role.OBSERVER);
        val cavil = createUser("Cavil");
        lobby.join(old, cavil, Role.PLAYER);
        lobby.kick(old, adama, cavil, true);
        val cancelled = lobby.host(adama, "Cancelled").id();
        lobby.cancel(cancelled, adama);
        val fresh = lobby.host(adama, "Fresh").id();
        val started = startedGame(adama);
        for (val game : new UUID[]{old, cancelled, started}) {
            age(game, Duration.ofHours(49));
        }

        cleanup.sweep();

        assertTrue(bundles.find(old).isEmpty());
        assertEquals(0, rows("participant", old));
        assertEquals(0, rows("game_ban", old));
        assertTrue(bundles.find(cancelled).isEmpty());
        assertTrue(bundles.find(fresh).isPresent());
        assertTrue(bundles.find(started).isPresent());
    }

    @Test
    void anOpenLobbyWithLessThanADayLeftIsWarnedInItsChatOnce() {
        val adama = createUser("Adama");
        val expiring = lobby.host(adama, "Expiring").id();
        chat.post(expiring, adama, "Anyone?");
        val cancelled = lobby.host(adama, "Cancelled").id();
        lobby.cancel(cancelled, adama);
        val fresh = lobby.host(adama, "Fresh").id();
        val started = startedGame(adama);
        for (val game : new UUID[]{expiring, cancelled, started}) {
            age(game, Duration.ofHours(25));
        }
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
        for (val game : new UUID[]{cancelled, fresh, started}) {
            assertEquals(List.of(), chat.history(game).messages());
        }
    }

    @Test
    void theWarningRoundsTheTimeLeftUp() {
        assertEquals("This lobby will be deleted in less than 24 hours if its game hasn't started by then.",
                Cleanup.deletionWarning(Duration.ofHours(23).plusMinutes(55)));
        assertEquals("This lobby will be deleted in less than 24 hours if its game hasn't started by then.",
                Cleanup.deletionWarning(Duration.ofHours(23).plusSeconds(30)));
        assertEquals("This lobby will be deleted in less than 1 hour if its game hasn't started by then.",
                Cleanup.deletionWarning(Duration.ofMinutes(30)));
        assertEquals("This lobby will be deleted in less than 1 hour if its game hasn't started by then.",
                Cleanup.deletionWarning(Duration.ofMinutes(-5)));
    }

    @Test
    void theGameWhoseRematchWasDeletedOffersANewOne() {
        val adama = createUser("Adama");
        val game = startedGame(adama);
        lobby.vote(game, adama, VoteKind.ABANDON, 0);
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

        val abandoned = bundles.find(olderRunning).orElseThrow();
        assertEquals(GameStatus.FINISHED, abandoned.status());
        assertEquals(EndReason.ABANDONED, abandoned.endReason());
        assertNotNull(abandoned.endedAt());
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
        jdbc.sql("UPDATE game_bundle SET created_at = :at, updated_at = :at WHERE id = :id")
                .param("at", Timestamp.from(Instant.now().minus(by)))
                .param("id", game)
                .update();
    }

    private long rows(String table, UUID game) {
        return jdbc.sql("SELECT count(*) FROM " + table + " WHERE game_bundle_id = :id")
                .param("id", game)
                .query(Long.class)
                .single();
    }
}
