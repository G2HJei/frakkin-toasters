package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class ChatLiveTest {

    @LocalServerPort
    int port;

    private final List<TestClient> clients = new ArrayList<>();
    private final List<UUID>       users   = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void aMessageReachesEveryoneAtTheTableWithItsWritersSeat() {
        startedGame();
        val adama = clients.get(0);
        val dualla = clients.get(3);

        adama.say("  Roslin is a Cylon.  ");

        for (val client : clients) {
            val line = client.nextChat("chat").get("message");
            assertEquals("Roslin is a Cylon.", line.get("text").stringValue());
            assertEquals(1, line.get("playerNumber").intValue());
        }

        dualla.say("He is bluffing");

        for (val client : clients) {
            val line = client.nextChat("chat").get("message");
            assertEquals("He is bluffing", line.get("text").stringValue());
            assertFalse(line.hasNonNull("playerNumber"), "an observer holds no seat");
        }
    }

    @Test
    void aMessageIsShortAndAUserWritesOnlySoManyInARow() {
        startedGame();
        val adama = clients.get(0);

        adama.say("x".repeat(Chat.MAX_LENGTH + 1));
        assertTrue(adama.nextChat("chatRejected").get("message").stringValue().contains("at most"));
        adama.say("   ");
        assertTrue(adama.nextChat("chatRejected").get("message").stringValue().contains("empty"));
        for (int i = 0; i < 5; i++) {
            adama.say("Action stations " + i);
            adama.nextChat("chat");
        }
        adama.say("one too many");
        assertTrue(adama.nextChat("chatRejected").get("message").stringValue().contains("Slow down"));
        for (int i = 0; i < 5; i++) {
            clients.get(1).nextChat("chat");
        }
        clients.get(1).assertNoChat();
    }

    @Test
    void aNewConnectionGetsTheLastMessages() {
        val game = startedGame();
        // two sockets race to the server: the second is sent once the first is stored, which it is before it reaches anyone
        clients.get(0).say("So say we all");
        clients.forEach(client -> client.nextChat("chat"));
        clients.get(3).say("Popcorn");
        clients.forEach(client -> client.nextChat("chat"));

        clients.get(1).connect(game);

        assertEquals(List.of("So say we all", "Popcorn"), texts(clients.get(1).nextChat("chatLog")));
    }

    // The chat starts in the lobby, which anyone may look into: its players and observers write there.
    @Test
    void everyoneWithTheLobbyOpenReadsItsChat() {
        val adama = client("Adama");
        val dualla = client("Dualla");
        val game = TestClient.lobby("Lobby chat", clients, List.of("OBSERVER"));
        val gaeta = client("Gaeta");
        gaeta.connect(game);
        for (val client : clients) {
            assertEquals(0, client.nextChat("chatLog").path("messages").size());
        }

        dualla.say("Good hunting");

        for (val client : clients) {
            assertEquals("Good hunting", client.nextChat("chat").get("message").get("text").stringValue());
        }
        gaeta.say("Can I play?");
        assertTrue(gaeta.nextChat("chatRejected").get("message").stringValue().contains("players and observers"));
        adama.assertNoChat();
    }

    @Test
    void theLobbysChatGoesOnAtTheTableUnderTheSeatsTheStartGives() {
        client("Adama");
        val roslin = client("Roslin");
        val starbuck = client("Starbuck");
        client("Gaeta");
        val game = TestClient.lobby("Lobby chat", clients, List.of("PLAYER", "PLAYER", "PLAYER"));
        clients.forEach(client -> client.nextChat("chatLog"));
        // two sockets race to the server: the second is sent once the first reached everyone
        starbuck.say("Seat 3 is mine");
        for (val client : clients) {
            assertEquals(3, client.nextChat("chat").get("message").get("playerNumber").intValue());
        }
        roslin.say("I'll sit this one out");
        for (val client : clients) {
            assertEquals(2, client.nextChat("chat").get("message").get("playerNumber").intValue());
        }
        // her seat, which makes her an observer, then the game
        roslin.leave();
        clients.getFirst().awaitRoom(room -> room.get("players").size() == 3 && room.get("observers").size() == 1);
        roslin.leave();
        clients.getFirst().awaitRoom(room -> room.get("observers").isEmpty());

        // seat 2 is free: the start closes the seats up, and Starbuck plays seat 2
        TestClient.start(clients);
        starbuck.connect(game);
        starbuck.next("game");
        starbuck.next("log");

        val chatLog = starbuck.nextChat("chatLog");
        // a lobby's seats change in its room alone: the chat tells none of it
        assertEquals(List.of("Seat 3 is mine", "I'll sit this one out"), texts(chatLog));
        val lines = chatLog.get("messages");
        assertEquals(2, lines.get(0).get("playerNumber").intValue());
        assertFalse(lines.get(1).hasNonNull("playerNumber"), "Roslin left the game");
        // a line names its writer by id, and the log names its writers: she is in no room now
        assertFalse(lines.get(1).has("name"));
        assertTrue(chatLog.get("names").get(lines.get(1).get("userId").stringValue()).stringValue().startsWith("Roslin "));
        // who isn't in the running game doesn't read it
        roslin.connect(game);
        roslin.awaitRoom(room -> room.get("status").stringValue().equals("RUNNING"));
        roslin.assertNoChat();
    }

    // Whoever takes a seat or leaves it, a bot too, is told at the table; an observer's coming and going isn't.
    @Test
    void theTableHearsWhoTookOrLeftASeat() {
        val game = startedGame();
        val adama = clients.get(0);
        val starbuck = clients.get(2);
        val dualla = clients.get(3);
        val others = List.of(adama, clients.get(1), dualla);

        starbuck.leave();

        for (val client : others) {
            val line = client.nextChat("chat").get("message");
            assertEquals("LEFT", line.get("seatChange").stringValue());
            assertEquals(3, line.get("playerNumber").intValue());
            assertEquals(users.get(2).toString(), line.get("userId").stringValue());
            assertFalse(line.has("admin"), "the codec leaves out a false");
        }

        dualla.takeSeat(3);

        for (val client : List.of(adama, clients.get(1))) {
            val line = client.nextChat("chat").get("message");
            assertEquals("TOOK", line.get("seatChange").stringValue());
            assertEquals(3, line.get("playerNumber").intValue());
            assertEquals(users.get(3).toString(), line.get("userId").stringValue());
        }

        // Starbuck watches since she left her seat, and now leaves the game
        starbuck.connect(game);
        starbuck.awaitRoom(room -> room.get("observers").size() == 1);
        starbuck.leave();
        adama.awaitRoom(room -> room.get("observers").isEmpty());

        adama.assertNoChat();
    }

    private static List<String> texts(JsonNode chatLog) {
        val texts = new ArrayList<String>();
        chatLog.get("messages").forEach(line -> texts.add(line.get("text").stringValue()));
        return texts;
    }

    private TestClient client(String name) {
        val client = new TestClient(port);
        users.add(client.login(name + " " + UUID.randomUUID().toString().substring(0, 6)));
        clients.add(client);
        return client;
    }

    private UUID startedGame() {
        for (val name : List.of("Adama", "Roslin", "Starbuck", "Dualla")) {
            client(name);
        }
        val game = TestClient.lobby("Chat", clients, List.of("PLAYER", "PLAYER", "OBSERVER"));
        // the lobby's connections read the chat too
        clients.forEach(client -> client.nextChat("chatLog"));
        TestClient.start(clients);
        for (val client : clients) {
            client.connect(game);
            client.next("game");
            client.next("log");
            assertEquals(0, client.nextChat("chatLog").path("messages").size());
        }
        return game;
    }
}
