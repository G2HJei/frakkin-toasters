package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// The silence and the idle time are short, so the sweep comes within the test. A connection that doesn't ping is closed
// as silent before it is idle.
@SpringBootTest(webEnvironment = RANDOM_PORT,
        properties = {"frakkin.socket-silence=3s", "frakkin.socket-idle=4s", "frakkin.socket-sweep=250ms"})
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class PresenceLiveTest {

    @LocalServerPort
    int port;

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

    @Test
    void aConnectionThatStopsPingingIsClosedAndOnePingingStays() throws Exception {
        val game = lobby();
        // one silent connection: two closed at once could push the room of the one into the other's closing
        clients.get(2).close();
        start(game);
        val pinging = clients.get(0);
        val silent = clients.get(1);

        for (int i = 0; i < 8; i++) {
            pinging.send(ping(true));
            assertEquals("pong", pinging.next("pong").get("type").stringValue());
            Thread.sleep(500);
        }

        assertEquals(CloseStatus.SESSION_NOT_RELIABLE.getCode(), silent.awaitClose());
        pinging.awaitRoom(room -> online(room).equals(Set.of(users.get(0))));
        pinging.send(ping(true));
        pinging.next("pong");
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
