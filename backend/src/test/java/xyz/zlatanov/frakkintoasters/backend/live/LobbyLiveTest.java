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
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// Everything from a game's lobby on goes over its socket: the room comes whenever it changes, the commands go out.
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class LobbyLiveTest {

    @LocalServerPort
    int                port;
    @Autowired
    ApplicationContext context;

    private final List<TestClient> clients = new ArrayList<>();
    private final List<UUID>       users   = new ArrayList<>();

    @AfterEach
    void close() {
        clients.forEach(TestClient::close);
    }

    @Test
    void anyoneOpensALobbyAndJoinsAndLeavesOverTheSocket() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        val game = adama.host("Lobby");
        adama.connect(game);
        adama.awaitRoom(room -> seated(room).equals(List.of(users.get(0))));

        // a visitor isn't in the game, so he doesn't show as there
        roslin.connect(game);
        assertEquals(List.of(users.get(0).toString()), strings(roslin.awaitRoom(room -> true).get("online")));
        roslin.join("PLAYER");

        for (val client : List.of(adama, roslin)) {
            client.awaitRoom(room -> seated(room).equals(users) && strings(room.get("online")).size() == 2);
        }

        // a player who leaves his seat observes, and an observer who leaves is out
        roslin.leave();
        adama.awaitRoom(room -> seated(room).equals(List.of(users.get(0))) && room.get("observers").size() == 1);
        roslin.leave();
        adama.awaitRoom(room -> room.get("observers").isEmpty());
        // he may come back on the same connection
        roslin.join("OBSERVER");
        adama.awaitRoom(room -> room.get("observers").size() == 1);
    }

    @Test
    void aRefusedCommandTellsOnlyItsConnectionWhy() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        TestClient.lobby("Refusals", clients, List.of("PLAYER"));

        roslin.start();

        assertEquals("Only the host starts the game", roslin.next("refused").get("message").stringValue());
        adama.assertNoRoom();
        adama.assertNothingCame();
        // nor does a lobby's connection play
        roslin.send(JsonNodeFactory.instance.objectNode().put("type", "status"));
        assertEquals("INVALID", roslin.next("rejected").get("reason").stringValue());
    }

    // The lobby's connections have no game: the start closes them, and each connects again as the viewer of its seat.
    @Test
    void theStartReconnectsEveryoneAsTheViewerOfHisSeat() {
        client("Adama");
        client("Roslin");
        val starbuck = client("Starbuck");
        val dualla = client("Dualla");
        val game = TestClient.lobby("Start", clients, List.of("PLAYER", "PLAYER", "PLAYER"));
        clients.get(1).leave(); // seat 2 is free: the start closes the seats up
        clients.getFirst().awaitRoom(room -> room.get("players").size() == 3);

        TestClient.start(clients);

        starbuck.connect(game);
        assertEquals(2, starbuck.next("game").get("game").get("viewer").get("playerNumber").intValue());
        dualla.connect(game);
        assertEquals(3, dualla.next("game").get("game").get("viewer").get("playerNumber").intValue());
        dualla.awaitRoom(room -> room.get("status").stringValue().equals("RUNNING"));
    }

    // The host sends all of the options at once, those at their default left out, and everyone gets the room with them.
    @Test
    void theHostsOptionsReachEveryone() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        TestClient.lobby("Options", clients, List.of("PLAYER"));

        adama.send(JournalCodec.parse("""
                {"type": "options", "options": {"bannedCharacters": ["SAUL_TIGH"], "resources": {"fuel": -2}, "finalFive": true}}"""));

        val options = roslin.awaitRoom(room -> !room.get("options").get("bannedCharacters").isEmpty()).get("options");
        assertEquals(List.of("SAUL_TIGH"), strings(options.get("bannedCharacters")));
        assertEquals(-2, options.get("resources").get("fuel").intValue());
        assertTrue(options.get("finalFive").booleanValue());
        assertFalse(options.get("personalGoals").booleanValue());

        roslin.send(JournalCodec.parse("{\"type\": \"options\", \"options\": {}}"));
        assertEquals("Only the host picks the options", roslin.next("refused").get("message").stringValue());
    }

    @Test
    void whoStartsAsACylonReachesTheWholeLobbyButNoTable() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        val game = context.getBean(Lobby.class).practice(users.getFirst(), "Toaster drill", null).id();
        adama.connect(game);
        roslin.connect(game);

        adama.send(JournalCodec.parse("{\"type\": \"startingCylon\", \"playerNumber\": 2}"));
        roslin.awaitRoom(room -> room.path("startingCylon").asInt(0) == 2);
        adama.send(JournalCodec.parse("{\"type\": \"startingCylon\", \"playerNumber\": null}"));
        roslin.awaitRoom(room -> room.path("startingCylon").isNull());
        roslin.send(JournalCodec.parse("{\"type\": \"startingCylon\", \"playerNumber\": 1}"));
        assertEquals("Only the host picks who starts as a Cylon", roslin.next("refused").get("message").stringValue());

        adama.send(JournalCodec.parse("{\"type\": \"startingCylon\", \"playerNumber\": 1}"));
        adama.awaitRoom(room -> room.path("startingCylon").asInt(0) == 1);
        TestClient.start(clients);
        adama.connect(game);
        assertFalse(adama.next("game").get("game").get("options").hasNonNull("startingCylon"));
        assertFalse(adama.awaitRoom(room -> true).hasNonNull("startingCylon"));
    }

    @Test
    void aLiveGameWaitsForEveryoneSeatedToBeHere() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        client("Gaeta");
        val game = TestClient.lobby("Live", clients, List.of("PLAYER", "OBSERVER"));
        adama.addBot("STEADY");
        adama.pace("LIVE", 30);
        clients.getLast().awaitRoom(room -> room.get("pace").stringValue().equals("LIVE")
                && room.get("minutesPerPlayer").intValue() == 30);
        clients.getLast().close(); // an observer may be away
        roslin.close();
        val away = adama.awaitRoom(room -> strings(room.get("online")).equals(List.of(users.getFirst().toString())));

        adama.start();

        val name = away.get("players").get(1).get("name").stringValue();
        assertEquals("A live game starts with everyone here. Away: " + name, adama.next("refused").get("message").stringValue());
        roslin.connect(game);
        adama.awaitRoom(room -> room.get("online").size() == 2);
        TestClient.start(List.of(adama, roslin));
        roslin.connect(game);
        assertEquals("RUNNING", roslin.awaitRoom(room -> true).get("status").stringValue());
    }

    @Test
    void aCancelClosesEveryonesConnectionForGood() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        val game = TestClient.lobby("Cancel", clients, List.of("OBSERVER"));

        adama.cancel();

        for (val client : clients) {
            assertEquals(ConnectionPool.CANCELLED.getCode(), client.awaitClose());
        }
        roslin.connect(game);
        assertEquals(ConnectionPool.CANCELLED.getCode(), roslin.awaitClose());
    }

    @Test
    void aBannedUserIsShutOutOfTheLobby() {
        val adama = client("Adama");
        val roslin = client("Roslin");
        val game = TestClient.lobby("Ban", clients, List.of("PLAYER"));

        adama.kick(users.get(1), true);

        assertEquals(ConnectionPool.BANNED.getCode(), roslin.awaitClose());
        adama.awaitRoom(room -> room.get("players").size() == 1);
        roslin.connect(game);
        assertEquals(ConnectionPool.BANNED.getCode(), roslin.awaitClose());
    }

    @Test
    void aGameThatIsntThereIsRefusedWithWhy() {
        val adama = client("Adama");

        adama.connect(UUID.randomUUID());

        assertEquals("No such game", adama.next("rejected").get("message").stringValue());
        assertEquals(CloseStatus.POLICY_VIOLATION.getCode(), adama.awaitClose());
    }

    // The old game's room names the rematch, which takes the players to its lobby.
    @Test
    void theHostOpensARematchAndEveryoneAtTheTableHearsOfIt() {
        val adama = client("Adama");
        client("Roslin");
        val starbuck = client("Starbuck");
        val game = TestClient.lobby("Rematch", clients, List.of("PLAYER", "PLAYER"));
        TestClient.start(clients);
        for (val client : clients) {
            client.connect(game);
            client.next("game");
        }
        EndedGame.of(context, game);
        starbuck.awaitRoom(room -> room.get("status").stringValue().equals("FINISHED"));

        adama.rematch();

        val rematch = starbuck.awaitRoom(room -> room.path("rematchId").isString()).get("rematchId").stringValue();
        starbuck.connect(UUID.fromString(rematch));
        val room = starbuck.awaitRoom(lobby -> true);
        assertEquals("LOBBY", room.get("status").stringValue());
        assertEquals(users, seated(room));
    }

    private TestClient client(String name) {
        val client = new TestClient(port);
        users.add(client.login(name + " " + UUID.randomUUID().toString().substring(0, 6)));
        clients.add(client);
        return client;
    }

    private static List<UUID> seated(JsonNode room) {
        val seated = new ArrayList<UUID>();
        room.get("players").forEach(player -> seated.add(UUID.fromString(player.get("userId").stringValue())));
        return seated;
    }

    private static List<String> strings(JsonNode array) {
        val strings = new ArrayList<String>();
        array.forEach(element -> strings.add(element.stringValue()));
        return strings;
    }
}
