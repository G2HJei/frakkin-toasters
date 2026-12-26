package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.FrakkinToastersApplication;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

@SpringBootTest(webEnvironment = RANDOM_PORT, properties = "frakkin.take-only-answers=false")
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class LiveGameTest {

    @LocalServerPort
    int port;

    @Autowired
    GameSessions        sessions;
    @Autowired
    JournalCodec        codec;
    @Autowired
    PostgreSQLContainer postgres;
    @Autowired
    JdbcClient          jdbc;

    private final List<TestClient> clients = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void threePlayersAndAnObserverPlayTheScriptedTurns() {
        scriptedGame();
        val tokens = new ArrayList<String>();
        tokens.add(clients.getFirst().token());
        val inMemory = ScriptedTurns.start();

        for (val next : ScriptedTurns.inputs()) {
            val input = next.apply(inMemory.view());
            input.applyTo(inMemory);
            val sender = clients.get(input.player() - 1);
            sender.awaitToken(tokens.getLast());
            tokens.add(send(sender, input));
        }

        for (val client : clients) {
            client.awaitToken(tokens.getLast());
            val received = client.received().stream()
                    .filter(message -> message.get("type").stringValue().equals("game"))
                    .map(message -> message.get("token").stringValue())
                    .toList();
            assertEquals(received, tokens.stream().filter(received::contains).toList());
        }
        assertEquals(5, clients.getLast().game().get("turn").get("number").intValue());
        for (int viewer = 1; viewer <= 4; viewer++) {
            assertNoCardsOfOthers(clients.get(viewer - 1), viewer);
        }
        val updates = clients.getLast().received().stream().filter(message -> message.has("interim")).toList();
        assertTrue(updates.size() > 3, "only " + updates.size() + " moves came with the games inside them");
        for (val update : updates) {
            assertEquals("update", update.get("type").stringValue());
            for (val interim : update.get("interim")) {
                assertTrue(interim.path("entry").intValue(0) < update.get("update").get("entries").size());
                assertFalse(interim.get("changed").isEmpty());
            }
        }
    }

    // A journal the replay can't follow: the move still reaches everyone, without the games inside it.
    @Test
    void aMoveGoesOutEvenWhenItsInterimGamesFail() {
        scriptedGame();
        val inMemory = ScriptedTurns.start();
        sessions.journal(currentGame).record(new BoardFact.LocationRepaired(Location.ARMORY));

        for (val next : ScriptedTurns.inputs().subList(0, 6)) {
            val input = next.apply(inMemory.view());
            input.applyTo(inMemory);
            val sender = clients.get(input.player() - 1);
            sender.awaitToken(clients.getLast().token());
            val token = send(sender, input);
            clients.forEach(client -> client.awaitToken(token));
        }

        assertTrue(clients.getLast().received().stream().noneMatch(message -> message.has("interim")));
    }

    @Test
    void aSubmitFromTheWrongPlayerOrWithAnOldTokenIsRejectedAndNobodyElseHearsOfIt() {
        scriptedGame();
        val inMemory = ScriptedTurns.start();
        val first = ScriptedTurns.inputs().getFirst().apply(inMemory.view());
        val other = clients.get(first.player() % 3);

        other.submit(codec.writeEvent(first.submit()));

        assertEquals("INVALID", other.next("rejected").get("reason").stringValue());
        clients.stream().filter(client -> client != other).forEach(TestClient::assertNothingCame);

        val oldToken = clients.get(first.player() - 1).token();
        first.applyTo(inMemory);
        send(clients.get(first.player() - 1), first);
        val firstToken = clients.get(first.player() - 1).token();
        clients.forEach(client -> client.awaitToken(firstToken));
        val second = ScriptedTurns.inputs().get(1).apply(inMemory.view());
        val sender = clients.get(second.player() - 1);

        sender.submit(oldToken, codec.writeEvent(second.submit()));

        assertEquals("STALE", sender.next("rejected").get("reason").stringValue());
        assertEquals(firstToken, sender.next("game").get("token").stringValue());
        clients.stream().filter(client -> client != sender).forEach(TestClient::assertNothingCame);
    }

    // Both holders are asked at once, in a game that waits for both. Neither hears of the other's answer, and the last one answers with the token he
    // was asked with.
    @Test
    void duringAnInterruptWindowTheOthersGetNoFrame() {
        val planning = new SkillCard(3, STRATEGIC_PLANNING);
        startGame(TestEngines.start(3, 7L, ObjectiveCard.KOBOL, GameOptions.builder().waitForInterrupts(true).build(), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                all(new GiveSkillCardEvent(2, planning), new GiveSkillCardEvent(3, new SkillCard(4, STRATEGIC_PLANNING))),
                single(new KeepTabsOnVisitorFailEvent()),
                single(new CylonsWinEvent())))));
        val holder = clients.get(1);
        val last = clients.get(2);
        assertEquals("Decide", holder.game().get("input").get("kind").stringValue());
        assertEquals("Decide", last.game().get("input").get("kind").stringValue());
        assertEquals("Waiting", clients.get(0).game().get("input").get("kind").stringValue());
        assertEquals(2, holder.game().get("input").get("answers").get("events").size());
        assertNull(clients.get(0).game().get("input").get("answers"));

        holder.submit(codec.writeEvent(PlayInterruptCardEvent.play(2, planning)));

        holder.next("update");
        assertEquals("Waiting", holder.next("game").get("game").get("input").get("kind").stringValue());
        List.of(clients.get(0), last, clients.get(3)).forEach(TestClient::assertNothingCame);

        // the host reveals who is left, with the token from before the answer nobody told him of
        val before = clients.stream().map(client -> client.game()).toList();
        clients.get(0).revealWaitedFor();
        for (val client : clients) {
            val revealed = client.next("update").get("update").get("entries").get(0);
            assertEquals("WaitRevealedLog", revealed.get("kind").stringValue());
            assertEquals(1, revealed.get("playerNumber").intValue());
            assertEquals(List.of(3), revealed.get("waitedFor").valueStream().map(JsonNode::intValue).toList());
            client.next("game");
        }
        assertEquals(before, clients.stream().map(client -> client.game()).toList());

        last.submit(codec.writeEvent(PlayInterruptCardEvent.pass(3)));
        for (val client : clients) {
            val game = client.nextGame();
            assertEquals("CYLONS", game.get("game").get("outcome").get("winner").stringValue());
        }
    }

    @Test
    void theServerRestartsInTheMiddleOfAGameAndTheClientsGoOn() {
        scriptedGame();
        val inMemory = ScriptedTurns.start();
        val inputs = ScriptedTurns.inputs();
        var before = clients.getFirst().token();
        for (val next : inputs.subList(0, 8)) {
            val input = next.apply(inMemory.view());
            input.applyTo(inMemory);
            val sender = clients.get(input.player() - 1);
            sender.awaitToken(before);
            before = send(sender, input);
        }

        clients.forEach(TestClient::close);
        try (val restarted = new SpringApplicationBuilder(FrakkinToastersApplication.class)
                .profiles("dev")
                .run("--server.port=0",
                        "--frakkin.take-only-answers=false",
                        "--spring.datasource.url=" + postgres.getJdbcUrl(),
                        "--spring.datasource.username=" + postgres.getUsername(),
                        "--spring.datasource.password=" + postgres.getPassword())) {
            val restartedPort = Integer.parseInt(restarted.getEnvironment().getProperty("local.server.port"));
            val game = currentGame;
            for (val client : clients) {
                client.connect(game, restartedPort);
                client.next("game");
                client.next("log");
            }
            var last = clients.getFirst().token();
            for (val next : inputs.subList(8, inputs.size())) {
                val input = next.apply(inMemory.view());
                input.applyTo(inMemory);
                val sender = clients.get(input.player() - 1);
                sender.awaitToken(last);
                last = send(sender, input);
            }
            for (val client : clients) {
                client.awaitToken(last);
            }
            assertEquals(5, clients.getFirst().game().get("turn").get("number").intValue());
        }
    }

    @Test
    void aGameSavedByAnotherVersionIsRefusedWithTheReasonBeforeTheClose() {
        val game = scriptedGame();
        val client = clients.getFirst();
        client.close();
        val older = JournalCodec.FORMAT_VERSION - 1;
        jdbc.sql("UPDATE game_bundle SET format_version = :older WHERE id = :id")
                .param("older", older)
                .param("id", game)
                .update();
        sessions.evict(game);

        client.connect(game);

        val rejected = client.next("rejected");
        assertEquals("UNAVAILABLE", rejected.get("reason").stringValue());
        assertTrue(rejected.get("message").stringValue().contains("format " + older), rejected.toString());
        assertEquals(1008, client.awaitClose()); // the client doesn't reconnect after it
    }

    private UUID currentGame;

    private UUID scriptedGame() {
        return startGame(ScriptedTurns.start());
    }

    private UUID startGame(GameEngine engine) {
        val suffix = UUID.randomUUID().toString().substring(0, 6);
        for (val name : List.of("Adama", "Roslin", "Starbuck", "Dualla")) {
            val client = new TestClient(port);
            client.login(name + " " + suffix);
            clients.add(client);
        }
        currentGame = TestClient.lobby("Live " + suffix, clients, List.of("PLAYER", "PLAYER", "OBSERVER"));
        // the scripted engine in place of the host's start: each connects again, as the table
        sessions.start(currentGame, engine);
        for (val client : clients) {
            client.connect(currentGame);
            client.next("game");
            client.next("log");
        }
        return currentGame;
    }

    private String send(TestClient client, ScriptedTurns.Input input) {
        if (input.submit() != null) {
            client.submit(codec.writeEvent(input.submit()));
        } else {
            val options = client.game().get("input").get("options");
            var index = -1;
            for (int i = 0; i < options.size(); i++) {
                if (options.get(i).equals(codec.values().write(input.choose(), xyz.zlatanov.frakkintoasters.event.Followup.class))) {
                    index = i;
                }
            }
            assertTrue(index >= 0, "the option is offered: " + options);
            client.choose(index);
        }
        return client.nextGame().get("token").stringValue();
    }



    private static void assertNoCardsOfOthers(JsonNode game, int viewer) {
        for (val player : game.path("players")) {
            if (player.get("number").intValue() == viewer) {
                continue;
            }
            for (val pile : List.of("skillCards", "loyaltyCards", "motiveCards", "mutinyCards", "superCrisisCards")) {
                assertFalse(player.get(pile).hasNonNull("cards"), "player " + viewer + " sees " + pile + " of "
                        + player.get("number"));
            }
        }
        for (val deck : game.path("decks")) {
            assertFalse(deck.hasNonNull("drawPile"));
        }
    }

    // An observer (viewer 4) sees nobody's.
    private static void assertNoCardsOfOthers(TestClient client, int viewer) {
        for (val message : client.received()) {
            val type = message.get("type").stringValue();
            if (type.equals("game")) {
                assertNoCardsOfOthers(message.get("game"), viewer);
            }
            message.path("interim").forEach(interim -> assertNoCardsOfOthers(interim.get("game"), viewer));
            if (type.equals("update") || type.equals("log")) {
                val entries = message.get(type).get("entries");
                for (val entry : entries) {
                    if (!entry.has("facts")) {
                        continue;
                    }
                    for (val fact : entry.get("facts")) {
                        if (!fact.get("kind").stringValue().equals("Shown")) {
                            continue;
                        }
                        val shown = fact.get("fact");
                        val kind = shown.get("kind").stringValue();
                        if (kind.equals("PlayerFact.CardsGained") || kind.equals("PlayerFact.CardsLost")
                                || kind.equals("PlayerFact.LoyaltyCardSeen") || kind.equals("PlayerFact.CardsSeen")) {
                            assertEquals(viewer, shown.get("playerNumber").intValue(), "player " + viewer + " sees " + shown);
                        }
                        assertNotEquals("DeckFact.CardsDrawn", kind);
                        assertNotEquals("DeckFact.DeckShuffled", kind);
                    }
                }
            }
        }
    }

}
