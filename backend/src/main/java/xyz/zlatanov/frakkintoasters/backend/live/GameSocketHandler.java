package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.bot.BotDriver;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.game.GameNotAvailableException;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.game.PassSettings;
import xyz.zlatanov.frakkintoasters.backend.game.RoomChanged;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.live.GameHandshakeInterceptor.Admission;
import xyz.zlatanov.frakkintoasters.backend.live.GameHandshakeInterceptor.Admitted;
import xyz.zlatanov.frakkintoasters.backend.live.GameHandshakeInterceptor.InLobby;
import xyz.zlatanov.frakkintoasters.backend.live.GameHandshakeInterceptor.Refused;
import xyz.zlatanov.frakkintoasters.backend.live.GameHandshakeInterceptor.Shut;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.Presence;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.backend.notes.PlayerNotes;
import xyz.zlatanov.frakkintoasters.backend.problem.ProblemReports;
import xyz.zlatanov.frakkintoasters.backend.wire.FrontendBuild;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Two sockets per user at most, to the games he opened last, each from its game's lobby on: the room, its commands
 * (seats, votes, the host's tools), the game and the chat.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GameSocketHandler extends TextWebSocketHandler {

    /**
     * The page runs another build of the frontend than this server serves, e.g. once the app is redeployed: it reloads
     * to get this one.
     */
    public static final CloseStatus NEW_BUILD = new CloseStatus(4002, "New build");

    // The page says goodbye: it left the table, or its tab closed. Its own 4000 is none: it gave up a lost network.
    private static final Set<Integer> LEFT_BY_THE_PAGE = Set.of(CloseStatus.NORMAL.getCode(),
            CloseStatus.GOING_AWAY.getCode(), CloseStatus.NO_STATUS_CODE.getCode());

    private final GameSessions                         sessions;
    private final Lobby                                lobby;
    private final ConnectionPool                       pool;
    private final RoomBroadcast                        rooms;
    private final Chat                                 chat;
    private final ProblemReports                       problems;
    private final PlayerNotes                          notes;
    private final Messages                             messages;
    private final JournalCodec                         codec;
    private final FrontendBuild                        frontend;
    private final BotDriver                            bots;
    private final Presence                             presence;
    private final Map<String, LiveConnection>          connections = new ConcurrentHashMap<>();
    // the server is stopping: the database may be gone before the sockets are
    private volatile boolean                           stopping;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(512 * 1024); // an injected event, at most
        val attributes = session.getAttributes();
        if (frontend.replaced((String) attributes.get(GameHandshakeInterceptor.BUILD))) {
            // before the game: the page reloads, and the connection of the new build is the one that plays
            close(session, NEW_BUILD);
            return;
        }
        val gameBundleId = (UUID) attributes.get(GameHandshakeInterceptor.GAME);
        val userId = (UUID) attributes.get(GameHandshakeInterceptor.USER);
        switch ((Admission) attributes.get(GameHandshakeInterceptor.ADMISSION)) {
            case Shut(var why) -> close(session, ConnectionPool.status(why));
            case Refused(var reason) -> {
                val connection = new LiveConnection(session, gameBundleId, userId, null, false);
                connection.send(messages.rejected("UNAVAILABLE", reason));
                // the client doesn't reconnect after this close, so the rejection has to reach it first
                connection.closeAfterSending(CloseStatus.POLICY_VIOLATION.withReason("The game can't be opened"));
            }
            case InLobby() -> admit(new LiveConnection(session, gameBundleId, userId, null, true));
            case Admitted(var viewer) -> admit(new LiveConnection(session, gameBundleId, userId, viewer, false));
        }
    }

    private void admit(LiveConnection connection) {
        connections.put(connection.sessionId(), connection);
        val lastSeen = lastSeenBefore(connection);
        presence.seen(connection.gameBundleId(), connection.userId(), Instant.now());
        if (connection.viewer() == null) {
            rooms.connected(connection, pool.add(connection));
            if (connection.lobby()) {
                // read once the connection is in the pool, as at the table
                connection.send(messages.chatLog(chat.history(connection.gameBundleId()), lastSeen));
            }
            return;
        }
        try {
            val arrived = new AtomicBoolean();
            sessions.connect(connection.gameBundleId(), connection.viewer(), frames -> {
                arrived.set(pool.add(connection));
                messages.of(frames).forEach(connection::send);
            });
            sessions.passModes(connection.gameBundleId(), connection.viewer(), connection.userId(),
                    modes -> connection.send(messages.autoPass(modes)));
            sessions.clock(connection.gameBundleId(), clock -> connection.send(messages.clock(clock, connection.viewer())));
            if (keepsNotes(connection)) {
                connection.send(messages.notes(notes.of(connection.gameBundleId(), connection.userId())));
            }
            // read once the connection is in the pool, so a message that comes meanwhile is in both: the client keeps
            // each once
            connection.send(messages.chatLog(
                    readsChat(connection) ? chat.history(connection.gameBundleId(), connection.viewer()) : Chat.ChatLog.EMPTY,
                    lastSeen));
            rooms.connected(connection, arrived.get());
        } catch (GameNotAvailableException e) {
            connection.send(messages.rejected("UNAVAILABLE", e.getMessage()));
            // the client doesn't reconnect after this close, so the rejection has to reach it first
            connection.closeAfterSending(CloseStatus.POLICY_VIOLATION.withReason("The game can't be opened"));
        }
    }

    // His participant's row only knows when he opened or closed the game: while another tab of his has it open, he was
    // there until that one was last heard. Null when he isn't in the game.
    private Instant lastSeenBefore(LiveConnection connection) {
        val stored = presence.lastSeen(connection.gameBundleId(), connection.userId());
        if (stored.isEmpty()) {
            return null;
        }
        return pool.of(connection.gameBundleId()).stream()
                .filter(other -> other.userId().equals(connection.userId()))
                .map(GameSocketHandler::lastHeard)
                .reduce(stored.get(), (one, other) -> one.isAfter(other) ? one : other);
    }

    // A phone that locks stops its page without closing the socket: he was there until the page went quiet, not until
    // the server noticed.
    private static Instant lastHeard(LiveConnection connection) {
        return Instant.now().minus(connection.silence());
    }

    @EventListener(ContextClosedEvent.class)
    void stopping() {
        stopping = true;
        connections.values().forEach(connection ->
                presence.seen(connection.gameBundleId(), connection.userId(), lastHeard(connection)));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage text) {
        val connection = connections.get(session.getId());
        if (connection == null) {
            return;
        }
        connection.heard();
        try {
            val message = JournalCodec.parse(text.getPayload());
            if (byTheUser(message)) {
                connection.interacted();
            }
            handle(connection, message);
        } catch (CodecException e) {
            connection.send(messages.rejected("INVALID", e.getMessage()));
        } catch (GameNotAvailableException e) {
            connection.send(messages.rejected("UNAVAILABLE", e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Message on {} failed", session.getId(), e);
            connection.send(messages.rejected("FAILURE", "The server failed"));
        }
    }

    // A ping only keeps the connection, unless the page says its user used it since the last one (ConnectionPool's idle
    // close).
    private static boolean byTheUser(JsonNode message) {
        return !"ping".equals(message.path("type").asString("")) || message.path("active").asBoolean(false);
    }

    private void handle(LiveConnection connection, JsonNode message) {
        val game = connection.gameBundleId();
        val user = connection.userId();
        val type = message.path("type").asString("");
        switch (type) {
            case "ping" -> connection.send(messages.pong());
            // the room's commands: everyone with the game open gets the room they change (RoomBroadcast)
            case "join" -> command(connection, () -> lobby.join(game, user, role(message)));
            case "leave" -> command(connection, () -> lobby.leave(game, user, message.path("toBot").asBoolean(false), preset(message)));
            case "start" -> command(connection, () -> lobby.start(game, user));
            case "kick" -> command(connection, () -> lobby.kick(game, user, kicked(message), message.path("ban").asBoolean(false)));
            case "cancel" -> command(connection, () -> lobby.cancel(game, user));
            case "takeSeat" -> command(connection, () -> lobby.takeSeat(game, user, message.path("playerNumber").asInt(0)));
            case "addBot" -> command(connection, () -> lobby.addBot(game, user, preset(message), seat(message)));
            case "removeBot" -> command(connection, () -> lobby.removeBot(game, user, message.path("playerNumber").asInt(0)));
            case "vote" -> command(connection, () -> lobby.vote(game, user, voteKind(message), message.path("playerNumber").asInt(0)));
            case "withdrawVote" ->
                    command(connection, () -> lobby.withdraw(game, user, voteKind(message), message.path("playerNumber").asInt(0)));
            case "rematch" -> command(connection, () -> lobby.rematch(game, user));
            case "objective" -> command(connection, () -> lobby.objective(game, user, objective(message)));
            case "options" -> command(connection, () -> lobby.options(game, user, options(message)));
            case "pace" -> command(connection, () -> lobby.pace(game, user, pace(message), message.path("minutesPerPlayer").asInt(0)));
            case "startingCylon" -> command(connection, () -> lobby.startingCylon(game, user, seat(message)));
            case "closeSeats" -> command(connection, () -> lobby.closeSeats(game, user, closedCount(message)));
            // the game's
            case "status" -> atTable(connection, viewer -> connection.send(messages.game(sessions.status(game, viewer))));
            case "history" -> atTable(connection, viewer -> messages.of(sessions.history(game, viewer)).forEach(connection::send));
            case "submit" -> atTable(connection, viewer -> reply(connection, sessions.submit(game, viewer, token(message), message.get("event"))));
            case "choose" -> atTable(connection, viewer -> {
                val option = message.get("option");
                if (option == null || !option.isInt()) {
                    throw new CodecException("A choice needs the index of an option");
                }
                reply(connection, sessions.choose(game, viewer, token(message), option.intValue()));
            });
            // the lobby's chat goes on at the table
            case "say" -> {
                if (connection.lobby()) {
                    say(connection, message);
                } else {
                    atTable(connection, viewer -> say(connection, message));
                }
            }
            case "reportProblem" -> atTable(connection, viewer -> reportProblem(connection, message));
            case "saveNotes" -> atTable(connection, viewer -> saveNotes(connection, message));
            case "undo" -> atTable(connection, viewer -> reply(connection, sessions.undo(game, viewer, user, token(message))));
            case "revealWaitedFor" -> atTable(connection, viewer ->
                    reply(connection, sessions.revealWaitedFor(game, viewer, user, token(message))));
            case "inject" -> atTable(connection, viewer -> reply(connection, sessions.inject(game, viewer, token(message), message.get("event"))));
            // the sandbox's user lets the bot answer the asked seat once, and hears why it answered so
            case "botAnswer" -> atTable(connection, viewer -> {
                if (!(viewer instanceof Viewer.Sandbox)) {
                    connection.send(messages.rejected("INVALID", "Only a sandbox's user lets the bot answer"));
                    return;
                }
                val answered = bots.answerOnce(game, token(message));
                reply(connection, answered.result());
                if (answered.answer() != null) {
                    connection.send(messages.botAnswered(answered.answer().policy(), answered.answer().reason()));
                }
            });
            case "autoPass" -> atTable(connection, viewer ->
                    reply(connection, sessions.changePassModes(game, viewer, PassSettings.validated(message.get("modes")))));
            case "cardsAhead" -> atTable(connection, viewer ->
                    reply(connection, sessions.chooseCardsAhead(game, viewer, user, message.get("event"))));
            default -> throw new CodecException("Unknown message type '" + type + "'");
        }
    }

    // A change that commits reaches everyone as the room; a refusal only the connection that asked, with why.
    private void command(LiveConnection connection, Runnable command) {
        try {
            command.run();
        } catch (ResponseStatusException e) {
            connection.send(messages.refused(e.getReason()));
        }
    }

    // A connection that gets only the room has no game to play or chat to write in.
    private void atTable(LiveConnection connection, Consumer<Viewer> command) {
        if (connection.viewer() == null) {
            connection.send(messages.rejected("INVALID", "You aren't at this game's table"));
            return;
        }
        command.accept(connection.viewer());
    }

    private void say(LiveConnection connection, JsonNode message) {
        try {
            chat.post(connection.gameBundleId(), connection.userId(), message.path("text").asString(""));
        } catch (Chat.Refused e) {
            connection.send(messages.chatRejected(e.getMessage()));
        }
    }

    // A line said while the game runs comes here under the game's lock, so it goes out between the moves it was said
    // between.
    @EventListener
    void posted(Chat.Posted posted) {
        val seen = new HashMap<Viewer, String>();
        pool.of(posted.gameBundleId()).stream()
                .filter(GameSocketHandler::readsChat)
                .forEach(connection -> connection.send(seen.computeIfAbsent(connection.viewer(),
                        viewer -> messages.chat(chat.seenBy(posted, viewer)))));
    }

    // Everyone with the lobby open reads its chat; then whoever is at the table, but in a sandbox. A user who isn't in a
    // running game gets only its room.
    private static boolean readsChat(LiveConnection connection) {
        return connection.viewer() == null ? connection.lobby() : Chat.reads(connection.viewer());
    }

    private void reportProblem(LiveConnection connection, JsonNode message) {
        try {
            val id = problems.report(connection.gameBundleId(), connection.userId(), message.path("text").asString(""));
            connection.send(messages.problemReported(id));
        } catch (ResponseStatusException e) {
            connection.send(messages.problemRefused(e.getReason()));
        }
    }

    // Every tab he has the game open in gets them, as each shows them.
    private void saveNotes(LiveConnection connection, JsonNode message) {
        if (!keepsNotes(connection)) {
            connection.send(messages.notesRefused("Only a player keeps notes"));
            return;
        }
        val text = message.path("text").asString("");
        try {
            notes.save(connection.gameBundleId(), connection.userId(), text);
            pool.broadcast(connection.gameBundleId(),
                    other -> keepsNotes(other) && other.userId().equals(connection.userId()), messages.notes(text));
        } catch (ResponseStatusException e) {
            connection.send(messages.notesRefused(e.getReason()));
        }
    }

    // A seat's player: an observer and a sandbox's user have no mat of their own, where the notes are.
    private static boolean keepsNotes(LiveConnection connection) {
        return connection.viewer() instanceof Viewer.PlayerViewer;
    }

    // An accepted command reached everyone through the pool already.
    private void reply(LiveConnection connection, CommandResult result) {
        if (result instanceof Rejected rejected) {
            connection.send(messages.rejected(rejected));
            if (rejected.game() != null) {
                connection.send(messages.game(rejected.game()));
            }
        }
    }

    private static String token(JsonNode message) {
        val token = message.get("token");
        return token != null && token.isString() ? token.stringValue() : null;
    }

    private static Role role(JsonNode message) {
        return constant(Role.class, message.path("as").asString("PLAYER"), "Join as a player or an observer");
    }

    private static ObjectiveCard objective(JsonNode message) {
        return constant(ObjectiveCard.class, message.path("objective").asString(""), "Which objective?");
    }

    private GameOptions options(JsonNode message) {
        return (GameOptions) codec.values().read(message.get("options"), GameOptions.class);
    }

    private static Pace pace(JsonNode message) {
        return constant(Pace.class, message.path("pace").asString(""), "Which game type?");
    }

    private static int closedCount(JsonNode message) {
        val count = message.path("count");
        if (!count.isInt()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "How many seats?");
        }
        return count.intValue();
    }

    // the default preset when none is given
    private static BotPreset preset(JsonNode message) {
        val preset = message.path("preset");
        return preset.isString() ? constant(BotPreset.class, preset.stringValue(), "No such bot") : null;
    }

    private static Integer seat(JsonNode message) {
        val seat = message.path("playerNumber");
        return seat.isInt() ? seat.intValue() : null;
    }

    private static VoteKind voteKind(JsonNode message) {
        return constant(VoteKind.class, message.path("kind").asString(""), "A vote needs a kind");
    }

    private static UUID kicked(JsonNode message) {
        try {
            return UUID.fromString(message.path("userId").asString(""));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Whom to remove?");
        }
    }

    private static <E extends Enum<E>> E constant(Class<E> type, String name, String refusal) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, refusal);
        }
    }

    private static void close(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException e) {
            log.debug("Closing {} failed", session.getId(), e);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        val connection = connections.remove(session.getId());
        if (connection != null) {
            if (!stopping) {
                // before he leaves the pool, so whoever finds him away finds since when
                presence.seen(connection.gameBundleId(), connection.userId(),
                        LEFT_BY_THE_PAGE.contains(status.getCode()) ? Instant.now() : lastHeard(connection));
            }
            val left = pool.remove(connection);
            connection.close(status);
            if (left) {
                rooms.changed(new RoomChanged(connection.gameBundleId()));
                presence.left(connection.gameBundleId(), connection.userId());
            }
            if (pool.of(connection.gameBundleId()).isEmpty()) {
                sessions.release(connection.gameBundleId());
            }
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Transport error on {}", session.getId(), exception);
    }
}
