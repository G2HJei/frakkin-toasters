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

import java.time.Instant;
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
    private final List<String>     names   = new ArrayList<>();
    // how many entries each client's log had as the game started
    private final List<Integer>    logged  = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    // Each gets it with its place in his own log, and never the journal's size, which would tell how much he isn't shown.
    @Test
    void aMessageReachesEveryoneAtTheTableWithItsWritersSeat() {
        val game = startedGame();
        val adama = clients.get(0);
        val dualla = clients.get(3);

        adama.say("  Roslin is a Cylon.  ");

        for (int client = 0; client < clients.size(); client++) {
            val line = clients.get(client).nextChat("chat").get("message");
            assertEquals("Roslin is a Cylon.", line.get("text").stringValue());
            assertEquals(1, line.get("playerNumber").intValue());
            assertEquals(logged.get(client), line.get("after").intValue());
            assertFalse(line.has("bot"), "the codec leaves out a false");
            assertFalse(line.has("sequence"));
        }
        val again = new TestClient(port);
        clients.add(again);
        again.login(names.get(1));
        again.connect(game);
        assertEquals(logged.get(1), written(again.nextChat("chatLog")).getLast().get("after").intValue());
        again.close();
        clients.removeLast();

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

    // What was said since he was last there is new to him: the play page says so while he is away, and his next connection
    // gets since when.
    @Test
    void whoComesBackIsToldSinceWhenHeWasAway() throws Exception {
        val game = startedGame();
        val adama = clients.get(0);
        val roslin = clients.get(1);
        adama.say("Roslin is here");
        val here = roslin.nextChat("chat").get("message");
        assertFalse(newChat(roslin, game), "she has the game open");
        Thread.sleep(50);

        roslin.leavePage();
        adama.awaitRoom(room -> room.get("online").size() == 3);
        assertFalse(newChat(roslin, game), "she read it");
        Thread.sleep(50);
        adama.say("Roslin is a Cylon");
        adama.awaitChat(line -> said(line, "Roslin is a Cylon"));

        assertTrue(newChat(roslin, game));
        assertFalse(newChat(adama, game), "his own words, and he has the game open");
        roslin.connect(game);
        val chatLog = roslin.nextChat("chatLog");
        val lastSeen = Instant.parse(chatLog.get("lastSeen").stringValue());
        assertTrue(lastSeen.isAfter(Instant.parse(here.get("at").stringValue())));
        assertTrue(lastSeen.isBefore(Instant.parse(written(chatLog).getLast().get("at").stringValue())));
        roslin.awaitRoom(room -> room.get("online").size() == 4);
        assertFalse(newChat(roslin, game));
    }

    // While the game is open in one tab, the others count what was said there as seen.
    @Test
    void anotherTabOfWhoIsThereStartsWhereTheFirstWasLastHeard() throws Exception {
        val game = startedGame();
        val roslin = clients.get(1);
        clients.get(0).say("So say we all");
        val line = roslin.nextChat("chat").get("message");
        Thread.sleep(50);
        roslin.say("So say we all!");
        roslin.nextChat("chat");
        val otherTab = new TestClient(port);
        clients.add(otherTab);
        otherTab.login(names.get(1));

        otherTab.connect(game);

        val lastSeen = Instant.parse(otherTab.nextChat("chatLog").get("lastSeen").stringValue());
        assertTrue(lastSeen.isAfter(Instant.parse(line.get("at").stringValue())));
    }

    // Who only looks into a lobby is in no game: nothing in its chat is new to him.
    @Test
    void whoIsNotInTheGameWasNeverSeen() {
        client("Adama");
        val game = TestClient.lobby("Looked into", clients, List.of());
        val gaeta = client("Gaeta");

        gaeta.connect(game);

        assertFalse(gaeta.nextChat("chatLog").hasNonNull("lastSeen"));
    }

    private static boolean newChat(TestClient client, UUID game) {
        for (val listed : client.get("/api/games").get("mine")) {
            if (listed.get("id").stringValue().equals(game.toString())) {
                return listed.get("newChat").booleanValue();
            }
        }
        throw new AssertionError("The game isn't among his");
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
        // Gaeta sat down last
        clients.forEach(client -> client.awaitChat(line -> tookSeat(line, users.get(3))));
        // two sockets race to the server: the second is sent once the first reached everyone
        starbuck.say("Seat 3 is mine");
        for (val client : clients) {
            assertEquals(3, client.awaitChat(line -> said(line, "Seat 3 is mine")).get("playerNumber").intValue());
        }
        roslin.say("I'll sit this one out");
        for (val client : clients) {
            assertEquals(2, client.awaitChat(line -> said(line, "I'll sit this one out")).get("playerNumber").intValue());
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
        assertEquals(List.of("Seat 3 is mine", "I'll sit this one out"), texts(chatLog));
        // the lobby's seat lines keep no seat: the lobby's 3 is no seat of the game
        assertEquals(List.of("TOOK " + users.get(1), "TOOK " + users.get(2), "TOOK " + users.get(3), "LEFT " + users.get(1)),
                seatLines(chatLog));
        val lines = written(chatLog);
        assertEquals(2, lines.get(0).get("playerNumber").intValue());
        assertFalse(lines.get(0).has("after"), "it was said before the game");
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

    // The lobby's chat tells who sat down or got up, a bot too, and how, without the lobby's seat, which the start closes
    // up; an observer's coming and going isn't told.
    @Test
    void theLobbyHearsWhoTookOrLeftASeat() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        val gaeta = client("Gaeta");
        val game = adama.host("Lobby seats");
        adama.connect(game);
        assertEquals(0, adama.nextChat("chatLog").path("messages").size());
        roslin.connect(game);

        roslin.join("PLAYER");
        assertLobbySeatLine(adama, "TOOK", users.get(1));
        roslin.leave();
        assertLobbySeatLine(adama, "LEFT", users.get(1));
        // in seat 2, which Roslin left
        adama.addBot("STEADY");
        val bot = UUID.fromString(adama.nextChat("chat").get("message").get("userId").stringValue());
        adama.removeBot(2);
        assertLobbySeatLine(adama, "REMOVED", bot);
        roslin.join("PLAYER");
        assertLobbySeatLine(adama, "TOOK", users.get(1));
        adama.kick(users.get(1), true);
        assertLobbySeatLine(adama, "BANNED", users.get(1));

        gaeta.connect(game);
        gaeta.join("OBSERVER");
        // the rooms before had Roslin observing
        adama.awaitRoom(room -> room.get("observers").size() == 1
                && room.get("observers").get(0).get("userId").stringValue().equals(users.get(2).toString()));
        gaeta.leave();
        adama.awaitRoom(room -> room.get("observers").isEmpty());
        adama.assertNoChat();
    }

    private static void assertLobbySeatLine(TestClient client, String change, UUID userId) {
        val line = client.nextChat("chat").get("message");
        assertEquals(change, line.get("seatChange").stringValue());
        assertEquals(userId.toString(), line.get("userId").stringValue());
        assertFalse(line.hasNonNull("playerNumber"), "a lobby's seat is no seat of the game");
    }

    private static boolean tookSeat(JsonNode line, UUID userId) {
        return line.path("seatChange").asString("").equals("TOOK") && line.path("userId").asString("").equals(userId.toString());
    }

    private static boolean said(JsonNode line, String text) {
        return line.path("text").asString("").equals(text);
    }

    // what the users wrote, past the seat lines
    private static List<String> texts(JsonNode chatLog) {
        return written(chatLog).stream().map(line -> line.get("text").stringValue()).toList();
    }

    private static List<JsonNode> written(JsonNode chatLog) {
        val lines = new ArrayList<JsonNode>();
        chatLog.get("messages").forEach(line -> {
            if (!line.hasNonNull("seatChange")) {
                lines.add(line);
            }
        });
        return lines;
    }

    // each seat line's change, its user and its seat, which a lobby's has none of
    private static List<String> seatLines(JsonNode chatLog) {
        val lines = new ArrayList<String>();
        chatLog.get("messages").forEach(line -> {
            if (line.hasNonNull("seatChange")) {
                lines.add(line.get("seatChange").stringValue() + " " + line.get("userId").stringValue()
                        + (line.hasNonNull("playerNumber") ? " " + line.get("playerNumber").intValue() : ""));
            }
        });
        return lines;
    }

    private TestClient client(String name) {
        val client = new TestClient(port);
        names.add(name + " " + UUID.randomUUID().toString().substring(0, 6));
        users.add(client.login(names.getLast()));
        clients.add(client);
        return client;
    }

    private UUID startedGame() {
        for (val name : List.of("Adama", "Roslin", "Starbuck", "Dualla")) {
            client(name);
        }
        val game = TestClient.lobby("Chat", clients, List.of("PLAYER", "PLAYER", "OBSERVER"));
        // the lobby's connections read the chat too: each hears Starbuck sit down
        clients.forEach(client -> client.awaitChat(line -> tookSeat(line, users.get(2))));
        TestClient.start(clients);
        for (val client : clients) {
            client.connect(game);
            client.next("game");
            logged.add(client.next("log").get("log").get("entries").size());
            assertEquals(List.of("TOOK " + users.get(1), "TOOK " + users.get(2)), seatLines(client.nextChat("chatLog")));
        }
        return game;
    }
}
