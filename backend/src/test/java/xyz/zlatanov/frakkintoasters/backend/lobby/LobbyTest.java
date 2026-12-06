package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.history.SiteHistory;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants.Participant;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameStarted;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class LobbyTest extends BackendTest {

    @Autowired
    Lobby       lobby;
    @Autowired
    GameBundles  bundles;
    @Autowired
    GameSessions sessions;

    @Test
    void theHostTakesTheFirstSeatAndOthersTheNextFreeOne() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");

        assertEquals(GameStatus.LOBBY, room.status());
        assertEquals(List.of(1), seats(room));
        val roslin = createUser("Roslin");
        assertEquals(List.of(1, 2), seats(lobby.join(room.id(), roslin, Role.PLAYER)));
        assertEquals(List.of(1, 2, 3), seats(lobby.join(room.id(), createUser("Starbuck"), Role.PLAYER)));
        lobby.leave(room.id(), roslin);
        assertEquals(List.of(1, 2, 3), seats(lobby.join(room.id(), createUser("Apollo"), Role.PLAYER)));
    }

    @Test
    void aUserIsInAGameOnceAndCanSwitchBeforeTheStart() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");
        val tigh = createUser("Tigh");
        lobby.join(room.id(), tigh, Role.PLAYER);

        assertConflict(() -> lobby.join(room.id(), tigh, Role.PLAYER));
        val switched = lobby.join(room.id(), tigh, Role.OBSERVER);
        assertEquals(List.of(1), seats(switched));
        assertEquals(List.of(tigh), switched.observers().stream().map(Participant::userId).toList());
        assertEquals(List.of(1, 2), seats(lobby.join(room.id(), tigh, Role.PLAYER)));
        assertConflict(() -> lobby.leave(room.id(), host)); // the host stays
    }

    @Test
    void theHostStartsWith3To7PlayersAndTheSeatsCloseUp() {
        val host = createUser("Adama");
        val room = lobby.host(host, "Galactica");
        val roslin = createUser("Roslin");
        lobby.join(room.id(), roslin, Role.PLAYER);
        assertConflict(() -> lobby.start(room.id(), host)); // 2 players
        val starbuck = createUser("Starbuck");
        lobby.join(room.id(), starbuck, Role.PLAYER);
        val apollo = createUser("Apollo");
        lobby.join(room.id(), apollo, Role.PLAYER);
        lobby.leave(room.id(), roslin);
        assertConflict(() -> lobby.start(room.id(), starbuck)); // not the host
        assertNull(room.startedAt());

        val started = lobby.start(room.id(), host);

        assertEquals(GameStatus.RUNNING, started.status());
        assertNotNull(started.startedAt());
        assertNull(started.endedAt());
        assertEquals(List.of(1, 2, 3), seats(started));
        assertEquals(List.of(host, starbuck, apollo), started.players().stream().map(Participant::userId).toList());
        // after the start, only observers join
        assertConflict(() -> lobby.join(room.id(), createUser("Gaeta"), Role.PLAYER));
        assertEquals(1, lobby.join(room.id(), createUser("Dualla"), Role.OBSERVER).observers().size());
        // a player who leaves now leaves his seat, see SeatsTest
        assertEquals(List.of(3), lobby.leave(room.id(), apollo).vacantSeats());
    }

    // The host's pick goes into the game's start (GameStarted journals it), and the rematch keeps it.
    @Test
    void theHostPicksTheObjectiveWhichTheGameAndItsRematchStartWith() {
        val host = createUser("Adama");
        val game = lobby.host(host, "Earth").id();
        val roslin = createUser("Roslin");
        lobby.join(game, roslin, Role.PLAYER);
        lobby.join(game, createUser("Starbuck"), Role.PLAYER);
        assertEquals(ObjectiveCard.KOBOL, lobby.room(game).objective());

        assertEquals(ObjectiveCard.EARTH, lobby.objective(game, host, ObjectiveCard.EARTH).objective());
        assertConflict(() -> lobby.objective(game, roslin, ObjectiveCard.KOBOL));
        lobby.start(game, host);

        assertEquals(new GameStarted(3, ObjectiveCard.EARTH), sessions.journal(game).facts().getFirst());
        assertConflict(() -> lobby.objective(game, host, ObjectiveCard.KOBOL));
        lobby.vote(game, host, VoteKind.ABANDON, 0);
        val rematch = lobby.rematch(game, host);
        assertEquals(ObjectiveCard.EARTH, rematch.objective());
        assertEquals(ObjectiveCard.EARTH, bundles.find(rematch.id()).orElseThrow().objective());
    }

    @Test
    void twoUsersRaceForTheLastSeat() throws Exception {
        val room = lobby.host(createUser("Adama"), "Galactica");
        for (int i = 2; i <= 6; i++) {
            lobby.join(room.id(), createUser("Pilot " + i), Role.PLAYER);
        }
        val racers = List.of(createUser("Kat"), createUser("Hotdog"));

        val start = new CountDownLatch(1);
        val outcomes = new ArrayList<String>();
        try (val threads = Executors.newFixedThreadPool(2)) {
            val futures = new ArrayList<Future<String>>();
            for (val racer : racers) {
                futures.add(threads.submit(() -> {
                    start.await();
                    try {
                        lobby.join(room.id(), racer, Role.PLAYER);
                        return "seated";
                    } catch (ResponseStatusException e) {
                        return "refused";
                    }
                }));
            }
            start.countDown();
            for (val future : futures) {
                outcomes.add(future.get());
            }
        }

        assertEquals(List.of("refused", "seated"), outcomes.stream().sorted().toList());
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), seats(lobby.room(room.id())));
    }

    @Test
    void theListShowsOpenLobbiesMyGamesAndRunningGames() {
        val me = createUser("Gaeta");
        val mine = lobby.host(me, "Mine");
        val open = lobby.host(createUser("Zarek"), "Open");
        val running = lobby.host(createUser("Cain"), "Running");
        lobby.join(running.id(), createUser("Fisk"), Role.PLAYER);
        lobby.join(running.id(), createUser("Shaw"), Role.PLAYER);
        lobby.start(running.id(), running.hostUserId());

        val games = lobby.games(me);

        assertTrue(ids(games.mine()).contains(mine.id()));
        assertTrue(ids(games.open()).contains(open.id()));
        assertFalse(ids(games.open()).contains(mine.id()));
        assertTrue(ids(games.running()).contains(running.id()));
        assertFalse(ids(games.open()).contains(running.id()));
    }

    @Test
    void theListShowsTheNewestLobbiesFirstAndTheRunningGamesByTheirStartTheLastFirst() {
        val older = lobby.host(createUser("Zarek"), "Older").id();
        val newer = lobby.host(createUser("Cain"), "Newer").id();
        val startedLast = started(createUser("Tigh"), "Started last");
        val startedFirst = started(createUser("Helo"), "Started first");
        // the older lobby changed last, and the game that started last was hosted first: neither counts
        hoursAgo(older, "created_at", 2);
        hoursAgo(older, "updated_at", 0);
        hoursAgo(newer, "created_at", 1);
        hoursAgo(newer, "updated_at", 1);
        hoursAgo(startedLast, "created_at", 5);
        hoursAgo(startedLast, "started_at", 1);
        hoursAgo(startedFirst, "created_at", 4);
        hoursAgo(startedFirst, "started_at", 2);

        val games = lobby.games(createUser("Gaeta"));

        assertEquals(List.of(newer, older), ids(games.open()).stream().filter(List.of(older, newer)::contains).toList());
        assertEquals(List.of(startedLast, startedFirst),
                ids(games.running()).stream().filter(List.of(startedLast, startedFirst)::contains).toList());
        val lobbyListed = games.open().stream().filter(game -> game.id().equals(newer)).findFirst().orElseThrow();
        assertNotNull(lobbyListed.createdAt());
        assertNull(lobbyListed.startedAt(), "a lobby hasn't started");
    }

    @Test
    void theListLeavesOutFinishedGamesAndAnnouncesTheSitesLastGamePlayedToItsEnd() {
        val me = createUser("Gaeta");
        val cain = createUser("Cain");
        val won = started(cain, "Won", cain, me);
        bundles.updateSummary(won, GameStatus.FINISHED, 9, Team.CYLONS, List.of());
        // the result of seat 2, whose character the start recorded
        jdbc.sql("""
                        UPDATE seat_result SET character = 'GAIUS_BALTAR', won = true, cylon = true
                        WHERE game_bundle_id = :game AND player_number = 2""")
                .param("game", won)
                .update();
        // abandoned after it: not played to its end
        val abandoned = started(me, "Abandoned", me);
        lobby.vote(abandoned, me, VoteKind.ABANDON, 0);
        val cancelled = lobby.host(me, "Cancelled").id();
        lobby.cancel(cancelled, me);

        val games = lobby.games(me);

        val listed = Stream.of(games.open(), games.mine(), games.running()).flatMap(List::stream)
                .map(Lobby.GameSummary::id).toList();
        for (val finished : List.of(won, abandoned, cancelled)) {
            assertFalse(listed.contains(finished));
        }
        val last = games.lastGame();
        assertEquals(won, last.id());
        assertEquals(Team.CYLONS, last.winnerTeam());
        assertEquals(List.of(1, 2, 3), last.seats().stream().map(SiteHistory.Seat::playerNumber).toList());
        val baltar = last.seats().get(1);
        assertEquals(me, baltar.userId());
        assertEquals(Character.GAIUS_BALTAR, baltar.character());
        assertEquals(true, baltar.won());
        assertEquals(true, baltar.cylon());
        assertNull(last.seats().getFirst().character(), "a seat without a result");
        assertEquals(won, lobby.games(createUser("Dualla")).lastGame().id(), "the same for everyone");
    }

    // A set of decisions asks several players at once: each of them is told the game waits for him.
    @Test
    void aGameWaitsForEveryPlayerItAsks() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        val tigh = createUser("Tigh");
        val room = lobby.host(adama, "Asks");
        lobby.join(room.id(), roslin, Role.PLAYER);
        lobby.join(room.id(), tigh, Role.PLAYER);
        lobby.start(room.id(), adama);

        bundles.updateSummary(room.id(), GameStatus.RUNNING, 1, null, List.of(2, 3));

        assertEquals(List.of(false, true, true), Stream.of(adama, roslin, tigh)
                .map(user -> lobby.games(user).mine().stream()
                        .filter(game -> game.id().equals(room.id()))
                        .findFirst().orElseThrow().waitingForMe())
                .toList());
    }

    // a game of three players: the host and the others given, filled up with new users
    private UUID started(UUID host, String name, UUID... players) {
        val game = lobby.host(host, name).id();
        for (val player : players) {
            if (!player.equals(host)) {
                lobby.join(game, player, Role.PLAYER);
            }
        }
        for (int seat = players.length; seat < Lobby.MIN_PLAYERS; seat++) {
            lobby.join(game, createUser("Crew " + seat), Role.PLAYER);
        }
        lobby.start(game, host);
        return game;
    }

    private void hoursAgo(UUID game, String column, int hours) {
        jdbc.sql("UPDATE game_bundle SET " + column + " = :at WHERE id = :game")
                .param("at", Timestamp.from(Instant.now().minus(Duration.ofHours(hours))))
                .param("game", game)
                .update();
    }

    private static List<Integer> seats(Lobby.Room room) {
        return room.players().stream().map(Participant::playerNumber).toList();
    }

    private static List<UUID> ids(List<Lobby.GameSummary> games) {
        return games.stream().map(Lobby.GameSummary::id).toList();
    }

    private static void assertConflict(Runnable call) {
        assertThrows(ResponseStatusException.class, call::run);
    }
}
