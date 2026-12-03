package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameNotAvailableException;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.wire.FrontendBuild;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class GameSocketHandler extends TextWebSocketHandler {

    /**
     * The page runs another build of the frontend than this server serves, e.g. once the app is redeployed: it reloads
     * to get this one.
     */
    public static final CloseStatus NEW_BUILD = new CloseStatus(4002, "New build");

    private final GameSessions                         sessions;
    private final ConnectionPool                       pool;
    private final Chat                                 chat;
    private final Messages                             messages;
    private final FrontendBuild                        frontend;
    private final Map<String, LiveConnection>          connections = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(512 * 1024); // an injected event, at most
        val attributes = session.getAttributes();
        if (frontend.replaced((String) attributes.get(GameHandshakeInterceptor.BUILD))) {
            // before the game: the page reloads, and the connection of the new build is the one that plays
            try {
                session.close(NEW_BUILD);
            } catch (IOException e) {
                log.debug("Closing {} failed", session.getId(), e);
            }
            return;
        }
        val connection = new LiveConnection(session, (UUID) attributes.get(GameHandshakeInterceptor.GAME),
                (UUID) attributes.get(GameHandshakeInterceptor.USER), (Viewer) attributes.get(GameHandshakeInterceptor.VIEWER));
        connections.put(session.getId(), connection);
        try {
            sessions.connect(connection.gameBundleId(), connection.viewer(), frames -> {
                pool.add(connection);
                messages.of(frames).forEach(connection::send);
            });
            // read once the connection is in the pool, so a message that comes meanwhile is in both: the client keeps
            // each once
            connection.send(messages.chatLog(chat.history(connection.gameBundleId(), connection.viewer())));
        } catch (GameNotAvailableException e) {
            connection.send(messages.rejected("UNAVAILABLE", e.getMessage()));
            // the client doesn't reconnect after this close, so the rejection has to reach it first
            connection.closeAfterSending(CloseStatus.POLICY_VIOLATION.withReason("The game can't be opened"));
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage text) {
        val connection = connections.get(session.getId());
        if (connection == null) {
            return;
        }
        connection.heard();
        try {
            handle(connection, JournalCodec.parse(text.getPayload()));
        } catch (CodecException e) {
            connection.send(messages.rejected("INVALID", e.getMessage()));
        } catch (GameNotAvailableException e) {
            connection.send(messages.rejected("UNAVAILABLE", e.getMessage()));
        } catch (RuntimeException e) {
            log.error("Message on {} failed", session.getId(), e);
            connection.send(messages.rejected("FAILURE", "The server failed"));
        }
    }

    private void handle(LiveConnection connection, JsonNode message) {
        val game = connection.gameBundleId();
        val viewer = connection.viewer();
        val type = message.path("type").asString("");
        switch (type) {
            case "ping" -> connection.send(messages.pong());
            case "status" -> connection.send(messages.game(sessions.status(game, viewer)));
            case "history" -> messages.of(sessions.history(game, viewer)).forEach(connection::send);
            case "submit" -> reply(connection, sessions.submit(game, viewer, token(message), message.get("event")));
            case "choose" -> {
                val option = message.get("option");
                if (option == null || !option.isInt()) {
                    throw new CodecException("A choice needs the index of an option");
                }
                reply(connection, sessions.choose(game, viewer, token(message), option.intValue()));
            }
            case "say" -> say(connection, message);
            case "undo" -> reply(connection, sessions.undo(game, viewer, connection.userId(), token(message)));
            case "inject" -> reply(connection, sessions.inject(game, viewer, token(message), message.get("event")));
            default -> throw new CodecException("Unknown message type '" + type + "'");
        }
    }

    private void say(LiveConnection connection, JsonNode message) {
        try {
            val line = chat.post(connection.gameBundleId(), connection.userId(), message.path("text").asString(""));
            pool.broadcast(connection.gameBundleId(), Chat::reads, messages.chat(line));
        } catch (Chat.Refused e) {
            connection.send(messages.chatRejected(e.getMessage()));
        }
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

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        val connection = connections.remove(session.getId());
        if (connection != null) {
            pool.remove(connection);
            connection.close(status);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Transport error on {}", session.getId(), exception);
    }
}
