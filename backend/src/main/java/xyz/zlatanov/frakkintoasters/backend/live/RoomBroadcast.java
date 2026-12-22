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
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.RoomChanged;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * The seats, the votes and who is online change outside the game, so its frames don't carry them: the lobby and the
 * table get the room as it is whenever it changes, and nothing else tells them. A room that can't be built closes the
 * connections it was for, so no page stays open with an old one: the client offers to connect again, which brings the
 * room. One whose game is gone closes them as the deletion does.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class RoomBroadcast {

    private final Lobby          lobby;
    private final ConnectionPool pool;
    private final Messages       messages;
    // A game's rooms are built and queued one at a time, so the last one queued is the last one built: two changes at
    // once never leave a table with the older room. Games share the locks, which costs little at this size.
    private final ReentrantLock[] locks = IntStream.range(0, 64).mapToObj(ignored -> new ReentrantLock())
            .toArray(ReentrantLock[]::new);
    // The server is stopping, and every table loses its connection: the database may be gone before the sockets are.
    private volatile boolean     stopping;

    @EventListener(ContextClosedEvent.class)
    void stopping() {
        stopping = true;
    }

    @EventListener
    void changed(RoomChanged changed) {
        val gameBundleId = changed.gameBundleId();
        push(gameBundleId, () -> pool.of(gameBundleId));
    }

    /**
     * A new connection gets the room, since its page may have missed a change while it was away; the others get it too
     * when the user just came, which changes who is online.
     */
    void connected(LiveConnection connection, boolean arrived) {
        val gameBundleId = connection.gameBundleId();
        push(gameBundleId, () -> arrived ? pool.of(gameBundleId) : Set.of(connection));
    }

    private void push(UUID gameBundleId, Supplier<Set<LiveConnection>> to) {
        val lock = locks[Math.floorMod(gameBundleId.hashCode(), locks.length)];
        lock.lock();
        try {
            if (stopping || pool.of(gameBundleId).isEmpty()) {
                return; // nobody has the game open
            }
            final Lobby.Room built;
            final String room;
            try {
                built = lobby.room(gameBundleId);
                room = messages.room(built);
            } catch (RuntimeException e) {
                if (gone(e)) {
                    // the deletion closes them too, but only after its commit, and a page listens to the first close
                    to.get().forEach(connection -> connection.closeAfterSending(ConnectionPool.DELETED));
                    return;
                }
                log.warn("The room of game {} couldn't be built, closing its connections", gameBundleId, e);
                to.get().forEach(connection -> connection.closeAfterSending(CloseStatus.SERVER_ERROR));
                return;
            }
            val ended = built.status() == GameStatus.FINISHED;
            to.get().forEach(connection -> {
                if (ended && connection.viewer() == null) {
                    // the game ended, which anyone may watch: a user who wasn't in it connects again, as an observer
                    connection.closeAfterSending(ConnectionPool.SEAT_CHANGED);
                } else {
                    connection.send(room);
                }
            });
        } finally {
            lock.unlock();
        }
    }

    private static boolean gone(RuntimeException e) {
        return e instanceof ResponseStatusException refused && refused.getStatusCode() == HttpStatus.NOT_FOUND;
    }
}
