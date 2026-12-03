package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

/**
 * The server serves the build in src/test/resources/static, stamped "served-build".
 */
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class NewBuildLiveTest {

    @LocalServerPort
    int port;

    private TestClient client;

    @AfterEach
    void close() {
        client.close();
    }

    @Test
    void aPageOfAnotherBuildIsClosedToReloadBeforeItGetsTheGame() {
        val game = sandbox();

        client.connect(game, "an-earlier-build");

        assertEquals(GameSocketHandler.NEW_BUILD.getCode(), client.awaitClose());
        client.assertNothingCame();
    }

    @Test
    void aPageOfTheServedBuildOrOfNoneGetsTheGame() {
        val game = sandbox();

        client.connect(game, "served-build");
        client.next("game");
        client.next("log");

        client.connect(game);
        client.next("game");
        client.next("log");
    }

    private UUID sandbox() {
        client = new TestClient(port);
        client.login("Gaeta " + UUID.randomUUID().toString().substring(0, 6));
        return UUID.fromString(client.post("/api/sandbox", "{\"playerCount\":3}").get("id").stringValue());
    }
}
