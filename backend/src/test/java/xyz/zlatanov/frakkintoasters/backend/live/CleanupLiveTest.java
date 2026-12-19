package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.housekeeping.Cleanup;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// What the cleanup does to the connections of a game it deletes (CleanupTest: which games it deletes).
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class CleanupLiveTest {

    @LocalServerPort
    int port;
    @Autowired
    Cleanup     cleanup;
    @Autowired
    GameBundles bundles;
    @Autowired
    JdbcClient  jdbc;

    private final List<TestClient> clients = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void whoeverHasALobbyOpenWhenItIsDeletedIsToldWhy() {
        val adama = client("Adama");
        val game = adama.host("Expired");
        adama.connect(game);
        adama.awaitRoom(room -> true);
        age(game, Duration.ofHours(49));

        cleanup.sweep();

        assertEquals(ConnectionPool.DELETED.getCode(), adama.awaitClose());
        assertTrue(bundles.find(game).isEmpty());
    }

    @Test
    void whoeverHasALobbyOpenReadsTheWarningThatItIsDeletedSoon() {
        val adama = client("Adama");
        val game = adama.host("Expiring");
        adama.connect(game);
        adama.nextChat("chatLog");
        age(game, Duration.ofHours(25));

        cleanup.sweep();

        val line = adama.nextChat("chat").get("message");
        assertTrue(line.get("admin").booleanValue());
        assertFalse(line.hasNonNull("userId"));
        assertTrue(line.get("text").stringValue().startsWith("This lobby will be deleted in less than"));
    }

    @Test
    void whoeverHasARunningGameOpenReadsTheWarningAndIsToldWhyOnceItIsDeleted() {
        val adama = client("Adama");
        val players = List.of(adama, client("Roslin"), client("Starbuck"));
        val game = TestClient.lobby("Resting", players, List.of("PLAYER", "PLAYER"));
        TestClient.start(players);
        adama.connect(game);
        adama.nextChat("chatLog");
        age(game, Duration.ofDays(6).plusHours(1));

        cleanup.sweep();

        val line = adama.nextChat("chat").get("message");
        assertTrue(line.get("admin").booleanValue());
        assertFalse(line.hasNonNull("userId"));
        assertTrue(line.get("text").stringValue().startsWith("This game will be deleted in less than"));
        age(game, Duration.ofDays(7).plusHours(1));

        cleanup.sweep();

        assertEquals(ConnectionPool.DELETED.getCode(), adama.awaitClose());
        assertTrue(bundles.find(game).isEmpty());
    }

    // so its user can look at its end
    @Test
    void aFinishedSandboxStaysWhileItsUserHasItOpen() {
        val user = client("Sandbox");
        val sandbox = UUID.fromString(user.post("/api/sandbox", "{\"playerCount\":3,\"seed\":5}").get("id").stringValue());
        user.connect(sandbox);
        user.next("game");
        jdbc.sql("UPDATE game_bundle SET status = 'FINISHED' WHERE id = :id").param("id", sandbox).update();

        cleanup.sweep();

        assertTrue(bundles.find(sandbox).isPresent());
        user.close();
        awaitDeleted(sandbox); // once the server has heard of the close
    }

    private void awaitDeleted(UUID game) {
        val until = Instant.now().plusSeconds(10);
        while (bundles.find(game).isPresent()) {
            assertTrue(Instant.now().isBefore(until), "The sandbox should have been deleted once closed");
            cleanup.sweep();
            sleep();
        }
    }

    private TestClient client(String name) {
        val client = new TestClient(port);
        client.login(name + " " + UUID.randomUUID().toString().substring(0, 6));
        clients.add(client);
        return client;
    }

    private void age(UUID game, Duration by) {
        jdbc.sql("UPDATE game_bundle SET created_at = :at, updated_at = :at WHERE id = :id")
                .param("at", Timestamp.from(Instant.now().minus(by)))
                .param("id", game)
                .update();
    }

    private static void sleep() {
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
