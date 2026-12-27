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
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// What closing the connections does to the games in memory (ReleaseTest: which games stay).
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class MemoryLiveTest {

    @LocalServerPort
    int            port;
    @Autowired
    GameSessions   sessions;
    @Autowired
    ConnectionPool pool;
    @Autowired
    ApplicationContext context;

    private final List<TestClient> clients = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void aSandboxGoesOnceItsUserClosesIt() {
        val user = client("Sandbox");
        val sandbox = UUID.fromString(user.post("/api/sandbox", "{\"playerCount\":3,\"seed\":5}").get("id").stringValue());
        user.connect(sandbox);
        user.next("game");
        assertTrue(sessions.cached(sandbox).isPresent());

        user.close();

        await(() -> sessions.cached(sandbox).isEmpty(), "The sandbox should have left memory once closed");
    }

    @Test
    void anEndedGameStaysWhileSomebodyHasItOpen() {
        val game = atTheTable();
        EndedGame.of(context, game);
        clients.get(1).close();
        clients.get(2).close();
        await(() -> pool.connected(game).size() == 1, "Two players should have left");

        assertTrue(sessions.cached(game).isPresent());

        clients.getFirst().close();

        await(() -> sessions.cached(game).isEmpty(), "The game should have left memory with its last player");
    }

    @Test
    void aRunningGameStaysOnceEveryoneClosesIt() {
        val game = atTheTable();

        clients.forEach(TestClient::close);
        await(() -> pool.connected(game).isEmpty(), "Everyone should have left");
        sessions.release(game);

        assertTrue(sessions.cached(game).isPresent());
    }

    // a game of three, each player connected to its table
    private UUID atTheTable() {
        for (int i = 1; i <= 3; i++) {
            client("Player " + i);
        }
        val game = TestClient.lobby("Memory", clients, List.of("PLAYER", "PLAYER"));
        TestClient.start(clients);
        for (val client : clients) {
            client.connect(game);
            client.next("game");
        }
        return game;
    }

    private TestClient client(String name) {
        val client = new TestClient(port);
        client.login(name + " " + UUID.randomUUID().toString().substring(0, 6));
        clients.add(client);
        return client;
    }

    private static void await(BooleanSupplier condition, String failure) {
        val until = Instant.now().plusSeconds(10);
        while (!condition.getAsBoolean()) {
            assertTrue(Instant.now().isBefore(until), failure);
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}
