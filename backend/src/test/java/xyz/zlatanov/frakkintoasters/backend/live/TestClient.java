package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.SneakyThrows;
import lombok.val;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TestClient implements AutoCloseable {

    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private final CookieManager                cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient                   http    = HttpClient.newBuilder().cookieHandler(cookies).build();
    private final LinkedBlockingQueue<JsonNode> inbox   = new LinkedBlockingQueue<>();
    // the chat's messages, apart from the game's, so a test of the game doesn't see them
    private final LinkedBlockingQueue<JsonNode> chats   = new LinkedBlockingQueue<>();
    // the room's too, which comes whenever a seat, a vote or who is online changes
    private final LinkedBlockingQueue<JsonNode> rooms   = new LinkedBlockingQueue<>();
    // and the auto-pass toggles, which come at the table's connection and after each change
    private final LinkedBlockingQueue<JsonNode> passes  = new LinkedBlockingQueue<>();
    // and the player's notes, which come there and after each save
    private final LinkedBlockingQueue<JsonNode> notes   = new LinkedBlockingQueue<>();
    // and a live game's clock, which comes there, with each new turn and with added time
    private final LinkedBlockingQueue<JsonNode> clocks  = new LinkedBlockingQueue<>();
    private final List<JsonNode>               received = new ArrayList<>();
    private       int                          port;
    private       WebSocket                    socket;
    // the listener of the socket opened last: one opened before it is ignored, its late close included
    private volatile Listener                  current;
    private       String                       token;
    private       JsonNode                     game;
    private       CompletableFuture<Integer>   closeCode = new CompletableFuture<>();

    TestClient(int port) {
        this.port = port;
    }

    UUID login(String name) {
        get("/api/login/providers");
        return UUID.fromString(post("/api/dev/login", "{\"name\":\"" + name + "\"}").get("id").stringValue());
    }

    UUID host(String name) {
        return UUID.fromString(post("/api/games", "{\"name\":\"" + name + "\"}").get("id").stringValue());
    }

    /**
     * The first client hosts a game, and the others join it over their sockets as the roles say ({@code PLAYER} or
     * {@code OBSERVER}): it returns once the host's room shows them all in the game, and there, and no room of theirs
     * comes after it.
     */
    static UUID lobby(String name, List<TestClient> clients, List<String> roles) {
        val host = clients.getFirst();
        val game = host.host(name);
        host.connect(game);
        host.awaitRoomOf(1);
        // One at a time: a room is built as it is pushed, so a join's room pushed late, after the next client came and
        // joined, would already show them all, and that client's own room would come after the method returned.
        for (int i = 1; i < clients.size(); i++) {
            clients.get(i).connect(game);
            clients.get(i).join(roles.get(i - 1));
            host.awaitRoomOf(i + 1);
        }
        return game;
    }

    // as many in the game as online
    private void awaitRoomOf(int count) {
        awaitRoom(room -> room.get("players").size() + room.get("observers").size() == count
                && room.get("online").size() == count);
    }

    /**
     * The host starts the lobby: every connection to it closes, for each client to connect again as the table.
     */
    static void start(List<TestClient> clients) {
        clients.getFirst().start();
        for (val client : clients) {
            assertEquals(ConnectionPool.SEAT_CHANGED.getCode(), client.awaitClose());
        }
    }

    @SneakyThrows
    JsonNode get(String path) {
        val response = http.send(HttpRequest.newBuilder(uri("http", path)).GET().build(), HttpResponse.BodyHandlers.ofString());
        return check(response);
    }

    @SneakyThrows
    JsonNode put(String path, String json) {
        val response = http.send(HttpRequest.newBuilder(uri("http", path))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build(), HttpResponse.BodyHandlers.ofString());
        return check(response);
    }

    @SneakyThrows
    JsonNode post(String path, String json) {
        val response = http.send(HttpRequest.newBuilder(uri("http", path))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build(), HttpResponse.BodyHandlers.ofString());
        return check(response);
    }

    @SneakyThrows
    JsonNode delete(String path) {
        val response = http.send(HttpRequest.newBuilder(uri("http", path))
                .header("X-XSRF-TOKEN", cookie("XSRF-TOKEN"))
                .DELETE()
                .build(), HttpResponse.BodyHandlers.ofString());
        return check(response);
    }

    void connect(UUID game, int serverPort) {
        open("/ws/games/" + game, serverPort);
    }

    void connect(UUID game) {
        connect(game, port);
    }

    // as a page of that build of the frontend
    void connect(UUID game, String build) {
        open("/ws/games/" + game + "?build=" + build, port);
    }

    @SneakyThrows
    private void open(String path, int serverPort) {
        if (socket != null) {
            socket.abort();
        }
        current = new Listener();
        inbox.clear(); // what the old connection had left
        chats.clear();
        rooms.clear();
        passes.clear();
        notes.clear();
        clocks.clear();
        closeCode = new CompletableFuture<>();
        port = serverPort;
        val cookieHeader = cookies.getCookieStore().getCookies().stream()
                .map(cookie -> cookie.getName() + "=" + cookie.getValue())
                .collect(Collectors.joining("; "));
        socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .header("Cookie", cookieHeader)
                .header("Origin", "http://localhost:" + port)
                .buildAsync(uri("ws", path), current)
                .get(10, TimeUnit.SECONDS);
    }

    void send(JsonNode message) {
        socket.sendText(JournalCodec.stringify(message), true).join();
    }

    void submit(JsonNode event) {
        val message = NODES.objectNode();
        message.put("type", "submit");
        message.put("token", token);
        message.set("event", event);
        send(message);
    }

    void submit(String withToken, JsonNode event) {
        val message = NODES.objectNode();
        message.put("type", "submit");
        message.put("token", withToken);
        message.set("event", event);
        send(message);
    }

    void choose(int option) {
        val message = NODES.objectNode();
        message.put("type", "choose");
        message.put("token", token);
        message.put("option", option);
        send(message);
    }

    @SneakyThrows
    JsonNode next(String type) {
        val message = inbox.poll(10, TimeUnit.SECONDS);
        if (message == null) {
            throw new AssertionError("No " + type + " message came");
        }
        read(message);
        if (!message.get("type").stringValue().equals(type)) {
            throw new AssertionError("Expected a " + type + " message, got " + message);
        }
        return message;
    }

    // the room's commands
    void join(String as) {
        send(command("join").put("as", as));
    }

    void leave() {
        send(command("leave"));
    }

    void start() {
        send(command("start"));
    }

    void cancel() {
        send(command("cancel"));
    }

    void pace(String pace, int minutesPerPlayer) {
        send(command("pace").put("pace", pace).put("minutesPerPlayer", minutesPerPlayer));
    }

    void rematch() {
        send(command("rematch"));
    }

    void kick(UUID userId, boolean ban) {
        send(command("kick").put("userId", userId.toString()).put("ban", ban));
    }

    void takeSeat(int playerNumber) {
        send(command("takeSeat").put("playerNumber", playerNumber));
    }

    void addBot(String preset) {
        send(command("addBot").put("preset", preset));
    }

    void removeBot(int playerNumber) {
        send(command("removeBot").put("playerNumber", playerNumber));
    }

    void vote(String kind, int playerNumber) {
        send(command("vote").put("kind", kind).put("playerNumber", playerNumber));
    }

    void withdrawVote(String kind, int playerNumber) {
        send(command("withdrawVote").put("kind", kind).put("playerNumber", playerNumber));
    }

    void revealWaitedFor() {
        send(command("revealWaitedFor").put("token", token));
    }

    private static ObjectNode command(String type) {
        return NODES.objectNode().put("type", type);
    }

    void say(String text) {
        val message = NODES.objectNode();
        message.put("type", "say");
        message.put("text", text);
        send(message);
    }

    void saveNotes(String text) {
        send(command("saveNotes").put("text", text));
    }

    /**
     * @return the text of a {@code notes}, why of a {@code notesRefused}
     */
    @SneakyThrows
    String nextNotes(String type) {
        val message = notes.poll(10, TimeUnit.SECONDS);
        if (message == null) {
            throw new AssertionError("No " + type + " message came");
        }
        assertEquals(type, message.get("type").stringValue());
        return message.get(type.equals("notes") ? "text" : "message").stringValue();
    }

    @SneakyThrows
    void assertNoNotes() {
        val message = notes.poll(500, TimeUnit.MILLISECONDS);
        if (message != null) {
            throw new AssertionError("No notes should have come, but got " + message);
        }
    }

    @SneakyThrows
    JsonNode nextAutoPass() {
        val message = passes.poll(10, TimeUnit.SECONDS);
        if (message == null) {
            throw new AssertionError("No autoPass message came");
        }
        return message.get("modes");
    }

    /**
     * @return what each seat has left, in milliseconds
     */
    @SneakyThrows
    List<Long> nextClock() {
        val message = clocks.poll(10, TimeUnit.SECONDS);
        if (message == null) {
            throw new AssertionError("No clock message came");
        }
        return message.get("seats").valueStream().map(seat -> seat.get("left").longValue()).toList();
    }

    @SneakyThrows
    void assertNoClock() {
        val message = clocks.poll(500, TimeUnit.MILLISECONDS);
        if (message != null) {
            throw new AssertionError("No clock should have come, but got " + message);
        }
    }

    @SneakyThrows
    JsonNode nextChat(String type) {
        val message = chats.poll(10, TimeUnit.SECONDS);
        if (message == null) {
            throw new AssertionError("No " + type + " message came");
        }
        if (!message.get("type").stringValue().equals(type)) {
            throw new AssertionError("Expected a " + type + " message, got " + message);
        }
        return message;
    }

    /**
     * The first chat line that meets the condition, said in a {@code chat} or among a {@code chatLog}'s, past the others:
     * a line written while the connection opened comes in both, and the lobby's seat lines race its {@code chatLog}.
     */
    @SneakyThrows
    JsonNode awaitChat(Predicate<JsonNode> condition) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (true) {
            val message = chats.poll(Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (message == null) {
                throw new AssertionError("No such chat line came");
            }
            val lines = new ArrayList<JsonNode>();
            switch (message.get("type").stringValue()) {
                case "chatLog" -> message.path("messages").forEach(lines::add);
                case "chat" -> lines.add(message.get("message"));
                default -> {
                }
            }
            for (val line : lines) {
                if (condition.test(line)) {
                    return line;
                }
            }
        }
    }

    @SneakyThrows
    void assertNoChat() {
        val message = chats.poll(500, TimeUnit.MILLISECONDS);
        if (message != null) {
            throw new AssertionError("No chat message should have come, but got " + message);
        }
    }

    /**
     * The first room to come that the condition holds for: one change can push it more than once, e.g. a seat change
     * that closes a connection and opens another.
     */
    @SneakyThrows
    JsonNode awaitRoom(Predicate<JsonNode> condition) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        JsonNode last = null;
        while (true) {
            val message = rooms.poll(Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (message == null) {
                throw new AssertionError("No such room came, the last was " + last);
            }
            last = message.get("room");
            if (condition.test(last)) {
                return last;
            }
        }
    }

    /**
     * The last room that came, once none came for a second.
     */
    @SneakyThrows
    JsonNode lastRoom() {
        JsonNode last = null;
        while (true) {
            val message = rooms.poll(1, TimeUnit.SECONDS);
            if (message == null) {
                if (last == null) {
                    throw new AssertionError("No room came");
                }
                return last;
            }
            last = message.get("room");
        }
    }

    @SneakyThrows
    void assertNoRoom() {
        val message = rooms.poll(500, TimeUnit.MILLISECONDS);
        if (message != null) {
            throw new AssertionError("No room should have come, but got " + message);
        }
    }

    @SneakyThrows
    JsonNode nextGame() {
        while (true) {
            val message = inbox.poll(10, TimeUnit.SECONDS);
            if (message == null) {
                throw new AssertionError("No game message came");
            }
            if (message.get("type").stringValue().equals("rejected")) {
                throw new AssertionError("Rejected: " + message);
            }
            read(message);
            if (message.get("type").stringValue().equals("game")) {
                return message;
            }
        }
    }

    @SneakyThrows
    void assertNothingCame() {
        val message = inbox.poll(500, TimeUnit.MILLISECONDS);
        if (message != null) {
            throw new AssertionError("Nothing should have come, but got " + message);
        }
    }

    // The log of a connection may trail its game message, in either order: only another message counts.
    @SneakyThrows
    void assertNothingCameButTheLog() {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500);
        while (true) {
            val left = deadline - System.nanoTime();
            val message = left <= 0 ? null : inbox.poll(left, TimeUnit.NANOSECONDS);
            if (message == null) {
                return;
            }
            if (!message.get("type").stringValue().equals("log")) {
                throw new AssertionError("Nothing should have come, but got " + message);
            }
        }
    }


    private void read(JsonNode message) {
        if (message.get("type").stringValue().equals("game")) {
            token = message.get("token").stringValue();
            game = message.get("game");
        }
    }

    void awaitToken(String expected) {
        while (!expected.equals(token)) {
            nextGame();
        }
    }

    JsonNode game() {
        return game;
    }

    @SneakyThrows
    int awaitClose() {
        return closeCode.get(10, TimeUnit.SECONDS);
    }

    boolean closedByServer() {
        return closeCode.isDone();
    }

    /**
     * Its tab closes, and says goodbye: {@link #close()} drops the connection without a word.
     */
    void leavePage() {
        socket.sendClose(1001, "").join();
        socket = null;
    }

    // a socket open, or not closed by this client yet
    boolean connected() {
        return socket != null;
    }

    boolean loggedIn() {
        return cookies.getCookieStore().getCookies().stream().anyMatch(cookie -> cookie.getName().equals("SESSION"));
    }
    String token() {
        return token;
    }

    List<JsonNode> received() {
        synchronized (received) {
            return List.copyOf(received);
        }
    }

    @Override
    public void close() {
        if (socket != null) {
            socket.abort();
            socket = null;
        }
    }

    private String cookie(String name) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals(name))
                .map(java.net.HttpCookie::getValue)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No " + name + " cookie"));
    }

    private URI uri(String scheme, String path) {
        return URI.create(scheme + "://localhost:" + port + path);
    }

    private static JsonNode check(HttpResponse<String> response) {
        if (response.statusCode() >= 300) {
            throw new AssertionError(response.statusCode() + " " + response.body());
        }
        return response.body().isEmpty() ? NODES.nullNode() : JournalCodec.parse(response.body());
    }

    private final class Listener implements WebSocket.Listener {

        private final StringBuilder partial = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            if (this != current) {
                return null;
            }
            partial.append(data);
            if (last) {
                val message = (ObjectNode) JournalCodec.parse(partial.toString());
                partial.setLength(0);
                synchronized (received) {
                    received.add(message);
                }
                if (message.get("type").stringValue().startsWith("chat")) {
                    chats.add(message);
                } else if (message.get("type").stringValue().equals("room")) {
                    rooms.add(message);
                } else if (message.get("type").stringValue().equals("autoPass")) {
                    passes.add(message);
                } else if (message.get("type").stringValue().startsWith("notes")) {
                    notes.add(message);
                } else if (message.get("type").stringValue().equals("clock")) {
                    clocks.add(message);
                } else {
                    inbox.add(message);
                }
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            if (this != current) {
                return null;
            }
            closeCode.complete(statusCode);
            return null;
        }
    }

}
