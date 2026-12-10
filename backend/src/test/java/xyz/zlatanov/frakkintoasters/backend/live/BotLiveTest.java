package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.bot.BotDriver;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// A person at the table with two bots: they take their seats over the socket, and they answer only what the game asks
// of them, each after the pace.
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class BotLiveTest {

    private static final Duration PACE = Duration.ofMillis(300);

    @LocalServerPort
    int port;

    @Autowired
    GameSessions sessions;
    @Autowired
    JournalCodec codec;
    @Autowired
    BotDriver    driver;

    private TestClient client;

    @AfterEach
    void close() {
        client.close();
        driver.pace(Duration.ZERO);
    }

    @Test
    void theBotsAnswerOnlyWhenAskedAndAfterThePace() {
        driver.pace(PACE);
        client = new TestClient(port);
        client.login("Kara");
        val game = client.host("With bots");
        client.connect(game);
        client.send(addBot("BOLD"));
        client.send(addBot(null));
        val room = client.awaitRoom(lobby -> lobby.get("players").size() == 3);
        assertEquals(List.of("BOLD", "STEADY"), presets(room));
        TestClient.start(List.of(client));
        client.connect(game);
        client.nextGame();

        val random = new Random(7);
        var answered = 0;
        var botsAnswered = 0;
        while (answered < 3 || botsAnswered < 3) {
            if (asksMe(client.game().get("input"))) {
                if (answered == 0) {
                    client.assertNothingCameButTheLog(); // the bots, who aren't asked, wait
                }
                answer(game, random);
                answered++;
                client.nextGame();
            } else {
                val asked = Instant.now();
                client.nextGame();
                assertTrue(Duration.between(asked, Instant.now()).compareTo(PACE.dividedBy(2)) >= 0,
                        "a bot answers after the pace");
                botsAnswered++;
            }
        }
    }

    // What the person picks: an answer the server's engine lists, as the table's would be.
    private void answer(UUID game, Random random) {
        val engine = sessions.cached(game).orElseThrow().engine();
        switch (engine.pendingInput().orElseThrow()) {
            case AwaitingDecision(var decision) -> client.submit(codec.writeEvent(
                    AnswerFinder.find(engine.view(), decision, random, finding -> {
                    }).orElseThrow()));
            case AwaitingDecisions set -> client.submit(codec.writeEvent(
                    AnswerFinder.find(engine.view(), set.decisionOf(1).orElseThrow(), random, finding -> {
                    }).orElseThrow()));
            case AwaitingChoice(int ignored, var options) -> client.choose(random.nextInt(options.size()));
        }
    }

    private static boolean asksMe(JsonNode input) {
        val kind = input.path("kind").asString("");
        return (kind.equals("Decide") || kind.equals("Choose")) && input.path("player").asInt() == 1;
    }

    private static JsonNode addBot(String preset) {
        val message = JsonNodeFactory.instance.objectNode().put("type", "addBot");
        return preset == null ? message : message.put("preset", preset);
    }

    private static List<String> presets(JsonNode room) {
        return StreamSupport.stream(room.get("players").spliterator(), false)
                .filter(player -> !player.path("bot").isNull())
                .map(player -> player.get("bot").stringValue())
                .toList();
    }
}
