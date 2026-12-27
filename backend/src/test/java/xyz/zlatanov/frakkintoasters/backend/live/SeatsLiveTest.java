package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class SeatsLiveTest {

    @LocalServerPort
    int                port;
    @Autowired
    ApplicationContext context;

    private final List<TestClient> clients = new ArrayList<>();
    private final List<UUID>       users   = new ArrayList<>();
    private final List<String>     names   = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void aSeatLeftAndTakenReconnectsBothUsersWithTheirNewViewer() {
        val game = startedGame();
        val starbuck = clients.get(2);
        val dualla = clients.get(3);

        starbuck.leave();

        assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), starbuck.awaitClose());
        starbuck.connect(game);
        assertEquals("Observer", starbuck.next("game").get("game").get("viewer").get("kind").stringValue());

        dualla.takeSeat(3);

        assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), dualla.awaitClose());
        dualla.connect(game);
        val viewer = dualla.next("game").get("game").get("viewer");
        assertEquals("PlayerViewer", viewer.get("kind").stringValue());
        assertEquals(3, viewer.get("playerNumber").intValue());
    }

    // The seats and the votes change outside the game: the table gets the room over its socket.
    @Test
    void everyoneAtTheTableGetsTheRoomWhenAVoteOrASeatChanges() {
        val game = startedGame();
        val adama = clients.getFirst();

        clients.get(1).vote("ABANDON", 0);
        adama.awaitRoom(room -> room.get("votes").size() == 1);

        clients.get(2).leave();
        adama.awaitRoom(room -> room.get("vacantSeats").size() == 1 && room.get("vacantSeats").get(0).intValue() == 3);

        clients.get(3).takeSeat(3);
        adama.awaitRoom(room -> room.get("vacantSeats").isEmpty() && users.get(3).toString().equals(holder(room, 3)));
    }

    // The user who is out of the game gets a close that says why, after which his client stays closed, and the others
    // the room without him.
    @Test
    void aUserOutOfTheGameGetsACloseThatSaysWhyAndTheOthersTheRoom() {
        val game = startedGame();
        val adama = clients.getFirst();
        val starbuck = clients.get(2);
        // both her tabs are connected, and leaving closes both
        val duallasOtherTab = tab(3);
        duallasOtherTab.connect(game);
        duallasOtherTab.next("game");

        adama.kick(users.get(2), true);

        assertEquals(ConnectionPool.BANNED.getCode(), starbuck.awaitClose());
        adama.awaitRoom(room -> holder(room, 3) == null);

        adama.kick(users.get(1), false);

        assertEquals(ConnectionPool.REMOVED.getCode(), clients.get(1).awaitClose());

        duallasOtherTab.leave();

        assertEquals(ConnectionPool.LEFT.getCode(), duallasOtherTab.awaitClose());
        assertEquals(ConnectionPool.LEFT.getCode(), clients.get(3).awaitClose());
    }

    // Each change builds the room and queues it in its own thread: changes at once still leave every table with the
    // room as it ends up.
    @Test
    void aTableEndsUpWithTheLatestRoomWhenChangesComeAtOnce() throws Exception {
        val game = startedGame();
        // a vote of each on another seat, none of which passes alone
        val voters = List.of(clients.get(1), clients.get(2));
        val seats = List.of(1, 2);
        try (ExecutorService threads = Executors.newFixedThreadPool(voters.size())) {
            val done = new ArrayList<Future<?>>();
            for (int i = 0; i < voters.size(); i++) {
                val voter = voters.get(i);
                val seat = seats.get(i);
                done.add(threads.submit(() -> {
                    for (int round = 0; round < 10; round++) {
                        voter.vote("VACATE", seat);
                        voter.withdrawVote("VACATE", seat);
                    }
                }));
            }
            for (val future : done) {
                future.get(60, TimeUnit.SECONDS);
            }
        }

        for (val client : List.of(clients.getFirst(), clients.get(3))) {
            assertTrue(client.lastRoom().get("votes").isEmpty());
        }
    }

    // A user who isn't in a running game gets its room, which he may join from, but not the game.
    @Test
    void anOutsiderOfARunningGameGetsTheRoomAndWatchesOnceHeJoins() {
        val game = startedGame();
        val stranger = client("Ellen");

        stranger.connect(game);

        stranger.awaitRoom(room -> room.get("status").stringValue().equals("RUNNING"));
        stranger.send(JsonNodeFactory.instance.objectNode().put("type", "status"));
        assertEquals("INVALID", stranger.next("rejected").get("reason").stringValue());
        stranger.assertNoChat();

        stranger.join("OBSERVER");

        assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), stranger.awaitClose());
        stranger.connect(game);
        assertEquals("Observer", stranger.next("game").get("game").get("viewer").get("kind").stringValue());
    }

    @Test
    void anAbandonedGameClosesEveryoneAndIsGone() {
        val game = startedGame();

        clients.getFirst().vote("ABANDON", 0);

        clients.forEach(client -> assertEquals(ConnectionPool.ABANDONED.getCode(), client.awaitClose()));
        assertTrue(context.getBean(GameBundles.class).find(game).isEmpty());
    }

    // One who had only the room when the game ended connects again, as anyone watching it.
    @Test
    void anyoneWatchesAFinishedGame() {
        val game = startedGame();
        val stranger = client("Ellen");
        stranger.connect(game);
        stranger.awaitRoom(room -> room.get("status").stringValue().equals("RUNNING"));

        EndedGame.of(context, game);

        assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), stranger.awaitClose());
        stranger.connect(game);
        val watched = stranger.next("game").get("game");
        assertEquals("Observer", watched.get("viewer").get("kind").stringValue());
        assertFalse(watched.hasNonNull("input"));
        stranger.next("log");
    }

    private UUID startedGame() {
        for (val name : List.of("Adama", "Roslin", "Starbuck", "Dualla")) {
            client(name);
        }
        val game = TestClient.lobby("Seats", clients, List.of("PLAYER", "PLAYER", "OBSERVER"));
        TestClient.start(clients);
        for (val client : List.copyOf(clients)) {
            client.connect(game);
            client.next("game");
            client.next("log");
        }
        return game;
    }

    private TestClient client(String name) {
        val client = new TestClient(port);
        names.add(name + " " + UUID.randomUUID().toString().substring(0, 6));
        users.add(client.login(names.getLast()));
        clients.add(client);
        return client;
    }

    // another tab of the user
    private TestClient tab(int index) {
        val client = new TestClient(port);
        client.login(names.get(index));
        clients.add(client);
        return client;
    }

    private static String holder(JsonNode room, int seat) {
        for (val player : room.get("players")) {
            if (player.get("playerNumber").intValue() == seat) {
                return player.get("userId").stringValue();
            }
        }
        return null;
    }
}
