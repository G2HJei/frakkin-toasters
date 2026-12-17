package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.CloseStatus;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.FrakkinToastersApplication;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.lobby.Presence;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// The silence and the idle time are short, so the sweep comes within the test. A connection that doesn't ping is closed
// as silent before it is idle.
@SpringBootTest(webEnvironment = RANDOM_PORT,
        properties = {"frakkin.socket-silence=3s", "frakkin.socket-idle=4s", "frakkin.socket-sweep=250ms"})
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class PresenceLiveTest {

    @TestConfiguration
    static class Leaving {

        private final List<Presence.Left> all = new CopyOnWriteArrayList<>();

        @EventListener
        void left(Presence.Left left) {
            all.add(left);
        }
    }

    @LocalServerPort
    int            port;
    @Autowired
    Presence       presence;
    @Autowired
    ConnectionPool pool;
    @Autowired
    Leaving        leaving;
    @Autowired
    PostgreSQLContainer postgres;

    private final List<TestClient> clients = new ArrayList<>();
    private final List<UUID>       users   = new ArrayList<>();
    private final List<String>     names   = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    // In the lobby as at the table, whoever has the game open is there: lobby() returns once all three are.
    @Test
    void aLobbyAndARunningGameShowWhoIsConnected() {
        val game = lobby();
        val adama = clients.getFirst();

        clients.get(2).close();
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(1))));

        start(game);
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(1))));
        clients.get(1).close();
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
    }

    // The silent one's user was there until it was last heard, not until the server gave it up.
    @Test
    void aConnectionThatStopsPingingIsClosedAndOnePingingStays() throws Exception {
        val game = lobby();
        // one silent connection: two closed at once could push the room of the one into the other's closing
        clients.get(2).close();
        start(game);
        val pinging = clients.get(0);
        val silent = clients.get(1);
        silent.send(ping(true));
        silent.next("pong");
        val lastHeard = Instant.now();

        for (int i = 0; i < 8; i++) {
            pinging.send(ping(true));
            assertEquals("pong", pinging.next("pong").get("type").stringValue());
            Thread.sleep(500);
        }

        assertEquals(CloseStatus.SESSION_NOT_RELIABLE.getCode(), silent.awaitClose());
        pinging.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
        val seen = presence.lastSeen(game, users.get(1)).orElseThrow();
        assertTrue(Math.abs(seen.toEpochMilli() - lastHeard.toEpochMilli()) < 1_000, seen + ", last heard " + lastHeard);
        pinging.send(ping(true));
        pinging.next("pong");
    }

    @Test
    void aUserIsLastSeenAsHeOpensTheGameAndAsHeClosesIt() throws Exception {
        val before = Instant.now();
        val game = lobby();
        assertFalse(presence.lastSeen(game, users.get(1)).orElseThrow().isBefore(before));
        assertEquals(Optional.empty(), presence.lastSeen(game, UUID.randomUUID()), "he isn't in the game");
        Thread.sleep(50);

        // Postgres keeps microseconds
        val leaves = Instant.now().truncatedTo(ChronoUnit.MICROS);
        clients.get(1).leavePage();
        clients.get(0).awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(2))));

        val left = presence.lastSeen(game, users.get(1)).orElseThrow();
        assertFalse(left.isBefore(leaves));

        // a connection that closes as silent after he was seen otherwise takes nothing back
        presence.seen(game, users.get(1), before);
        assertEquals(left, presence.lastSeen(game, users.get(1)).orElseThrow());
        Thread.sleep(50);
        clients.get(1).connect(game);
        clients.get(1).awaitRoom(room -> online(room).size() == 3);
        assertTrue(presence.lastSeen(game, users.get(1)).orElseThrow().isAfter(left));
    }

    // Whoever has a game open as the server stops was there until then: the database is still there for it, and the
    // sockets close after it.
    @Test
    void whoIsConnectedAsTheServerStopsWasLastSeenThen() throws Exception {
        val game = lobby();
        clients.forEach(TestClient::close);
        final Instant stops;
        try (val other = new SpringApplicationBuilder(FrakkinToastersApplication.class)
                .profiles("dev")
                .run("--server.port=0",
                        "--spring.datasource.url=" + postgres.getJdbcUrl(),
                        "--spring.datasource.username=" + postgres.getUsername(),
                        "--spring.datasource.password=" + postgres.getPassword())) {
            val otherPort = Integer.parseInt(other.getEnvironment().getProperty("local.server.port"));
            val roslin = clients.get(1);
            roslin.connect(game, otherPort);
            roslin.awaitRoom(room -> online(room).equals(Set.of(users.get(1))));
            Thread.sleep(500);
            roslin.send(ping(true));
            roslin.next("pong");
            stops = Instant.now();
        }

        // until the server last heard him, just before
        val seen = presence.lastSeen(game, users.get(1)).orElseThrow();
        assertTrue(Math.abs(seen.toEpochMilli() - stops.toEpochMilli()) < 400, seen + ", stopped " + stops);
        assertTrue(presence.lastSeen(game, users.get(0)).orElseThrow().isBefore(seen));
    }

    // Who has a game open in two tabs leaves it with the last of them.
    @Test
    void aUserLeavesAGameWithHisLastConnectionToIt() throws Exception {
        val game = lobby();
        val adama = clients.get(0);
        val roslin = clients.get(1);
        val otherTab = tab(1);
        otherTab.connect(game);
        otherTab.awaitRoom(room -> online(room).size() == 3);

        roslin.leavePage();
        adama.assertNoRoom();
        assertTrue(pool.connected().contains(users.get(1)));
        assertEquals(0, timesLeft(game, 1));

        otherTab.leavePage();
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(2))));
        assertFalse(pool.connected().contains(users.get(1)));
        for (int i = 0; i < 100 && timesLeft(game, 1) == 0; i++) {
            Thread.sleep(20); // the room goes out first
        }
        assertEquals(1, timesLeft(game, 1));
    }

    // Roslin and Starbuck only have the game open: they never ask for the play page's games.
    @Test
    void thePlayPageListsWhoHasAGameOpen() {
        lobby();

        val online = new ArrayList<String>();
        clients.getFirst().get("/api/games").get("online").forEach(user -> online.add(user.get("name").stringValue()));

        assertTrue(online.containsAll(names), online + " without one of " + names);
    }

    private long timesLeft(UUID game, int index) {
        return leaving.all.stream().filter(new Presence.Left(game, users.get(index))::equals).count();
    }

    // A ping keeps the connection, but only one that says its user used the page keeps it open for him.
    @Test
    void aConnectionWhoseUserIsAwayIsClosedAndOneWhoseUserIsThereStays() throws Exception {
        val game = lobby();
        clients.get(2).close();
        start(game);
        val there = clients.get(0);
        val away = clients.get(1);

        for (int i = 0; i < 12; i++) {
            there.send(ping(true));
            there.next("pong");
            if (!away.closedByServer()) {
                away.send(ping(false));
            }
            Thread.sleep(500);
        }

        assertEquals(ConnectionPool.IDLE.getCode(), away.awaitClose());
        there.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
        there.send(ping(false));
        there.next("pong");
    }

    // A user has two connections: the games he opened last. Opening the same game again never shows him away; a third
    // tab closes his oldest, and once both are to another game he is away from the first.
    @Test
    void aUserHasTwoConnectionsToTheGamesHeOpenedLast() {
        val game = lobby();
        val adama = clients.get(0);
        val roslin = clients.get(1);
        clients.get(2).close();
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(1))));

        val otherTab = tab(1);
        otherTab.connect(game);

        otherTab.awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(1))));
        roslin.send(ping(true));
        roslin.next("pong");
        adama.assertNoRoom();

        val elsewhere = otherTab.host("Elsewhere");
        tab(1).connect(elsewhere);

        assertEquals(ConnectionPool.REPLACED.getCode(), roslin.awaitClose());
        otherTab.send(ping(true));
        otherTab.next("pong");
        adama.assertNoRoom();

        tab(1).connect(elsewhere);

        assertEquals(ConnectionPool.REPLACED.getCode(), otherTab.awaitClose());
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
    }

    // Who is online is part of the room: the others at the table get it when a user's connection opens and when it
    // closes.
    @Test
    void theTableGetsTheRoomWhenSomeoneComesOrGoes() {
        val game = lobby();
        val adama = clients.get(0);
        clients.get(1).close();
        clients.get(2).close();
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
        adama.start();
        assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), adama.awaitClose());
        adama.connect(game);
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));

        clients.get(1).connect(game);
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0), users.get(1))));

        clients.get(1).close();
        adama.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
    }

    // every client connected to the lobby
    private UUID lobby() {
        for (val name : List.of("Adama", "Roslin", "Starbuck")) {
            val client = new TestClient(port);
            names.add(name + " " + UUID.randomUUID().toString().substring(0, 6));
            users.add(client.login(names.getLast()));
            clients.add(client);
        }
        return TestClient.lobby("Presence", clients, List.of("PLAYER", "PLAYER"));
    }

    // another tab of the user
    private TestClient tab(int index) {
        val client = new TestClient(port);
        client.login(names.get(index));
        clients.add(client);
        return client;
    }

    private static JsonNode ping(boolean active) {
        return JsonNodeFactory.instance.objectNode().put("type", "ping").put("active", active);
    }

    // the clients still connected to the lobby connect again to the game
    private void start(UUID game) {
        clients.getFirst().start();
        for (val client : clients) {
            if (client.connected()) {
                assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), client.awaitClose());
                client.connect(game);
                client.next("game");
                client.next("log");
            }
        }
    }

    private static Set<UUID> online(JsonNode room) {
        val online = new HashSet<UUID>();
        room.get("online").forEach(id -> online.add(UUID.fromString(id.stringValue())));
        return online;
    }
}
