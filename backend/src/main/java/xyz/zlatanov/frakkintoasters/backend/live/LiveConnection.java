package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * It sends from its own queue with one writer, so a slow browser holds up only itself, never the game.
 */
@Slf4j
public final class LiveConnection {

    static final int     MAX_QUEUED = 512;

    private final WebSocketSession      session;
    private final UUID                  gameBundleId;
    private final UUID                  userId;
    private final Viewer                viewer;
    private final boolean               lobby;
    private final BlockingQueue<Outgoing> queue = new LinkedBlockingQueue<>(MAX_QUEUED);
    private final Thread                  writer;
    private volatile long                 heardAt = System.nanoTime();
    // opening the game counts: the user just did
    private volatile long                 interactedAt = heardAt;

    private sealed interface Outgoing {
    }

    private record Text(String json) implements Outgoing {
    }

    private record Close(CloseStatus status) implements Outgoing {
    }

    LiveConnection(WebSocketSession session, UUID gameBundleId, UUID userId, Viewer viewer, boolean lobby) {
        this.session = session;
        this.gameBundleId = gameBundleId;
        this.userId = userId;
        this.viewer = viewer;
        this.lobby = lobby;
        this.writer = Thread.ofVirtual().name("ws-" + session.getId()).start(this::write);
    }

    String sessionId() {
        return session.getId();
    }

    public UUID gameBundleId() {
        return gameBundleId;
    }

    public UUID userId() {
        return userId;
    }

    /**
     * @return none while the connection gets only the room: in a lobby, or for a user who isn't in the running game
     */
    public Viewer viewer() {
        return viewer;
    }

    /**
     * @return whether it opened to the game in its lobby: it has no viewer, and the start closes it
     */
    public boolean lobby() {
        return lobby;
    }

    void heard() {
        heardAt = System.nanoTime();
    }

    Duration silence() {
        return Duration.ofNanos(System.nanoTime() - heardAt);
    }

    void interacted() {
        interactedAt = System.nanoTime();
    }

    Duration idle() {
        return Duration.ofNanos(System.nanoTime() - interactedAt);
    }

    /**
     * Never blocks: a connection whose queue is full is closed.
     */
    public void send(String json) {
        if (!queue.offer(new Text(json))) {
            log.warn("Connection {} fell behind, closing it", session.getId());
            close(CloseStatus.SESSION_NOT_RELIABLE.withReason("Fell behind"));
        }
    }

    public void close(CloseStatus status) {
        // The writer closes the session itself, and the container runs the handler's close in its thread, which goes on
        // to push the room: interrupted, that thread's database calls would fail.
        if (Thread.currentThread() != writer) {
            writer.interrupt();
        }
        closeSession(status);
    }

    public void closeAfterSending(CloseStatus status) {
        if (!queue.offer(new Close(status))) {
            close(status);
        }
    }

    private void closeSession(CloseStatus status) {
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (IOException e) {
            log.debug("Closing {} failed", session.getId(), e);
        }
    }

    // The container's send has a time limit: a send that hangs fails, and the connection closes.
    private void write() {
        try {
            while (session.isOpen()) {
                switch (queue.take()) {
                    case Text(var json) -> session.sendMessage(new TextMessage(json));
                    case Close(var status) -> {
                        // the writer itself closes, so it isn't interrupted in the middle of the close frame
                        closeSession(status);
                        return;
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            log.debug("Sending on {} failed", session.getId(), e);
            close(CloseStatus.SESSION_NOT_RELIABLE);
        }
    }
}
