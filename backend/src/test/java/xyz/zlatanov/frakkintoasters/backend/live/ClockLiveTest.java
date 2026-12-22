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
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.engine.SecretTestEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

// Who is sent a live game's clock, and when (LiveClockTest: what it says). The time is the real one here, so what is left
// is known but for the seconds the test takes.
@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "frakkin.take-only-answers=false")
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class ClockLiveTest {

    private static final long HALF_AN_HOUR = 30 * 60_000;
    private static final long TEST_TIME    = 30_000;

    @LocalServerPort
    int port;

    @Autowired
    GameSessions sessions;
    @Autowired
    JournalCodec codec;
    @Autowired
    JdbcClient   jdbc;

    private final List<TestClient> clients = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    // His own time is exact and the others' are the rounded ones.
    @Test
    void whoeverConnectsIsSentHisTimeExactAndTheOthersAsTheyShow() {
        val game = liveGame(asksPlayer1ThenPlayer2InSecret());
        jdbc.sql("UPDATE game_bundle SET time_left = '{1700000,1600000,1500000}', time_shown = '{1740000,1620000,1500000}' WHERE id = :id")
                .param("id", game).update();
        sessions.evict(game);

        connect(game);

        assertLeft(List.of(1_700_000L, 1_620_000L, 1_500_000L), 1, clients.get(0).nextClock());
        assertLeft(List.of(1_740_000L, 1_600_000L, 1_500_000L), 1, clients.get(1).nextClock());
        assertLeft(List.of(1_740_000L, 1_620_000L, 1_500_000L), 1, clients.get(3).nextClock());
    }

    @Test
    void noMoveSendsTheClockButANewTurnAndAddedTimeDo() {
        val game = liveGame(ScriptedTurns.start());
        connect(game);
        clients.forEach(TestClient::nextClock);
        val inMemory = ScriptedTurns.start();
        val inputs = ScriptedTurns.inputs();
        for (int i = 0; i < 5; i++) {
            val input = inputs.get(i).apply(inMemory.view());
            input.applyTo(inMemory);
            val sender = clients.get(input.player() - 1);
            sender.submit(codec.writeEvent(input.submit()));
            val token = sender.nextGame().get("token").stringValue();
            clients.forEach(client -> client.awaitToken(token));
        }
        assertEquals(1, inMemory.view().turn().number());
        for (val client : clients) {
            assertTrue(client.nextClock().stream().allMatch(left -> left <= HALF_AN_HOUR && left > HALF_AN_HOUR - 60_000));
        }

        clients.getFirst().vote("EXTRA_TIME", 0);

        for (val client : clients) {
            val line = client.next("update").get("update").get("entries").get(0);
            assertEquals("TimeAddedLog", line.get("kind").stringValue());
            assertEquals(List.of(1, 30), List.of(line.get("playerNumber").intValue(), line.get("minutes").intValue()));
            assertFalse(line.has("voted"), "it was the host");
            assertTrue(client.nextClock().stream().allMatch(left -> left > HALF_AN_HOUR));
        }
        clients.getFirst().assertNoClock();
        clients.forEach(client -> assertEquals(3, clocksOf(client), "at the connection, the turn and the added time"));
    }

    // Whoever comes to the table twice in a secret wait sees every time fall alike, the asked one's among them.
    @Test
    void theClocksOfASecretWaitDontTellWhomItAsks() throws InterruptedException {
        val game = liveGame(asksPlayer1ThenPlayer2InSecret());
        clients.getFirst().connect(game);
        clients.getFirst().nextGame();
        clients.getFirst().submit(codec.writeEvent(new NoOpEvent(1)));
        clients.getFirst().next("log");
        clients.getFirst().nextGame();
        jdbc.sql("UPDATE game_bundle SET time_left = '{1700000,1700000,1700000}', time_shown = '{1740000,1740000,1740000}' WHERE id = :id")
                .param("id", game).update();
        sessions.evict(game);

        val observer = clients.getLast();
        observer.connect(game);
        val first = observer.nextClock();
        Thread.sleep(50);
        observer.connect(game);
        val second = observer.nextClock();

        assertEquals(1, new HashSet<>(first).size(), first.toString());
        assertEquals(1, new HashSet<>(second).size(), second.toString());
        assertTrue(second.getFirst() < first.getFirst());
        val roslin = clients.get(1);
        roslin.connect(game);
        val hers = roslin.nextClock();
        assertTrue(hers.get(1) < 1_700_000, "her own is exact");
        assertTrue(hers.get(0) > 1_700_000);
    }

    @Test
    void aPbemGameSendsNoClock() {
        val game = game(asksPlayer1ThenPlayer2InSecret(), "PBEM");
        connect(game);

        clients.getFirst().submit(codec.writeEvent(new NoOpEvent(1)));
        clients.getFirst().nextGame();

        clients.getFirst().assertNoClock();
        clients.forEach(client -> assertEquals(0, clocksOf(client)));
    }

    private static long clocksOf(TestClient client) {
        return client.received().stream().filter(message -> message.get("type").stringValue().equals("clock")).count();
    }

    private static GameEngine asksPlayer1ThenPlayer2InSecret() {
        return TestEngines.start(3, 7L, new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)),
                single(new PlayerDecisionEvent<>(2, SecretTestEvent.class)),
                single(new CylonsWinEvent()))));
    }

    // the seat waited for pays, and nobody else
    private static void assertLeft(List<Long> expected, int asked, List<Long> left) {
        for (int seat = 1; seat <= expected.size(); seat++) {
            val had = expected.get(seat - 1);
            val has = left.get(seat - 1);
            assertTrue(seat == asked ? has <= had && has > had - TEST_TIME : has.equals(had),
                    "seat " + seat + " has " + has + " of " + had);
        }
    }

    private void connect(UUID game) {
        for (val client : clients) {
            client.connect(game);
            client.next("game");
            client.next("log");
        }
    }

    private UUID liveGame(GameEngine engine) {
        return game(engine, "LIVE");
    }

    private UUID game(GameEngine engine, String pace) {
        val suffix = UUID.randomUUID().toString().substring(0, 6);
        for (val name : List.of("Adama", "Roslin", "Starbuck", "Dualla")) {
            val client = new TestClient(port);
            client.login(name + " " + suffix);
            clients.add(client);
        }
        val game = TestClient.lobby("Clock " + suffix, clients, List.of("PLAYER", "PLAYER", "OBSERVER"));
        clients.getFirst().pace(pace, 30);
        clients.getLast().awaitRoom(room -> room.get("pace").stringValue().equals(pace)
                && room.get("minutesPerPlayer").intValue() == 30);
        // the scripted engine in place of the host's start: each connects again, as the table
        sessions.start(game, engine);
        return game;
    }
}
