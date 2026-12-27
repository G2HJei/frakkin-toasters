package xyz.zlatanov.frakkintoasters.backend.live;

import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import xyz.zlatanov.frakkintoasters.backend.game.Disconnect;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink;
import xyz.zlatanov.frakkintoasters.backend.game.SeatClock;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Component
public class ConnectionPool implements ProjectionSink {

    public static final CloseStatus SEAT_CHANGED = new CloseStatus(4001, "Seat changed");
    // 4002 is GameSocketHandler.NEW_BUILD
    public static final CloseStatus LEFT         = new CloseStatus(4003, "Left the game");
    public static final CloseStatus REMOVED      = new CloseStatus(4004, "Removed by the host");
    public static final CloseStatus BANNED       = new CloseStatus(4005, "Banned by the host");
    public static final CloseStatus CANCELLED    = new CloseStatus(4006, "Canceled by the host");
    public static final CloseStatus DELETED      = new CloseStatus(4007, "The game was deleted");
    // the user opened games in two other tabs or windows since: a user has at most CONNECTIONS_PER_USER at a time
    public static final CloseStatus REPLACED     = new CloseStatus(4008, "Opened elsewhere");
    public static final CloseStatus IDLE         = new CloseStatus(4009, "Idle");
    public static final CloseStatus ABANDONED    = new CloseStatus(4010, "The game was abandoned");

    static final int CONNECTIONS_PER_USER = 2;

    private final Messages                                     messages;
    private final Duration                                     silence;
    private final Duration                                     idle;
    private final ConcurrentHashMap<UUID, Set<LiveConnection>> games = new ConcurrentHashMap<>();
    // each user's connections, the oldest first, changed only within compute, which holds his key
    private final ConcurrentHashMap<UUID, Deque<LiveConnection>> users = new ConcurrentHashMap<>();

    public record Summary(int connections, int users, int games, int atTable) {
    }

    /**
     * @param silence how long a connection may stay silent: the client pings every 20 seconds, so one that is quiet
     *                for longer lost its network, and its user shows as away
     * @param idle    how long a connection stays open while its user doesn't touch the game: no command, and no ping
     *                that says he used the page
     */
    public ConnectionPool(Messages messages, @Value("${frakkin.socket-silence:60s}") Duration silence,
                          @Value("${frakkin.socket-idle:30m}") Duration idle) {
        this.messages = messages;
        this.silence = silence;
        this.idle = idle;
    }

    /**
     * The connection joins its user's: past {@link #CONNECTIONS_PER_USER} his oldest closes with {@link #REPLACED},
     * after this one is in, so a user who opens the same game again never shows as away.
     *
     * @return whether the user had no other connection to the game: he came, and shows as online now
     */
    public boolean add(LiveConnection connection) {
        val arrived = new AtomicBoolean();
        games.compute(connection.gameBundleId(), (ignored, connections) -> {
            val all = connections == null ? ConcurrentHashMap.<LiveConnection>newKeySet() : connections;
            arrived.set(!holds(all, connection.userId()));
            all.add(connection);
            return all;
        });
        val replaced = new ArrayList<LiveConnection>();
        users.compute(connection.userId(), (ignored, connections) -> {
            val all = connections == null ? new ArrayDeque<LiveConnection>() : connections;
            if (!all.contains(connection)) {
                all.addLast(connection);
            }
            while (all.size() > CONNECTIONS_PER_USER) {
                replaced.add(all.removeFirst());
            }
            return all;
        });
        replaced.forEach(oldest -> oldest.closeAfterSending(REPLACED));
        return arrived.get();
    }

    /**
     * @return whether it was the user's last connection to the game: he left, and shows as away now
     */
    public boolean remove(LiveConnection connection) {
        users.computeIfPresent(connection.userId(), (ignored, connections) -> {
            connections.remove(connection);
            return connections.isEmpty() ? null : connections;
        });
        val left = new AtomicBoolean();
        games.computeIfPresent(connection.gameBundleId(), (ignored, connections) -> {
            left.set(connections.remove(connection) && !holds(connections, connection.userId()));
            return connections.isEmpty() ? null : connections;
        });
        return left.get();
    }

    private static boolean holds(Set<LiveConnection> connections, UUID userId) {
        return connections.stream().anyMatch(connection -> connection.userId().equals(userId));
    }

    public Set<LiveConnection> of(UUID gameBundleId) {
        return Set.copyOf(games.getOrDefault(gameBundleId, Set.of()));
    }

    public void broadcast(UUID gameBundleId, Predicate<LiveConnection> to, String json) {
        for (val connection : of(gameBundleId)) {
            if (to.test(connection)) {
                connection.send(json);
            }
        }
    }

    @Override
    public Set<UUID> connected(UUID gameBundleId) {
        return of(gameBundleId).stream().map(LiveConnection::userId).collect(Collectors.toSet());
    }

    @Override
    public Set<UUID> connected() {
        return Set.copyOf(users.keySet());
    }

    public Summary summary() {
        val all = games.values().stream().flatMap(Set::stream).toList();
        return new Summary(all.size(),
                (int) all.stream().map(LiveConnection::userId).distinct().count(),
                (int) all.stream().map(LiveConnection::gameBundleId).distinct().count(),
                (int) all.stream().filter(connection -> connection.viewer() != null).count());
    }

    // A silent connection lost its network, and closes at once; an idle one gets what is queued first.
    @Scheduled(fixedDelayString = "${frakkin.socket-sweep:15s}")
    void sweep() {
        games.values().forEach(connections -> connections.forEach(connection -> {
            if (connection.silence().compareTo(silence) > 0) {
                connection.close(CloseStatus.SESSION_NOT_RELIABLE.withReason("Silent"));
            } else if (connection.idle().compareTo(idle) > 0) {
                connection.closeAfterSending(IDLE);
            }
        }));
    }

    /**
     * Closes the user's connections to the game once they sent what is queued. After {@link #SEAT_CHANGED} the client
     * reconnects at once, and the handshake gives the new connection the viewer of the seat he holds now; after the
     * others it stays closed.
     */
    @Override
    public void disconnect(UUID gameBundleId, UUID userId, Disconnect why) {
        for (val connection : of(gameBundleId)) {
            if (connection.userId().equals(userId)) {
                connection.closeAfterSending(status(why));
            }
        }
    }

    @Override
    public void disconnectEveryone(UUID gameBundleId, Disconnect why) {
        of(gameBundleId).forEach(connection -> connection.closeAfterSending(status(why)));
    }

    static CloseStatus status(Disconnect why) {
        return switch (why) {
            case SEAT_CHANGED -> SEAT_CHANGED;
            case LEFT -> LEFT;
            case REMOVED -> REMOVED;
            case BANNED -> BANNED;
            case CANCELLED -> CANCELLED;
            case ABANDONED -> ABANDONED;
            case DELETED -> DELETED;
        };
    }

    @Override
    public void passModes(UUID gameBundleId, UUID userId, PassModes modes) {
        broadcast(gameBundleId, connection -> connection.viewer() != null && connection.userId().equals(userId),
                messages.autoPass(modes));
    }

    @Override
    public void clock(UUID gameBundleId, SeatClock clock) {
        for (val connection : games.getOrDefault(gameBundleId, Set.of())) {
            if (connection.viewer() != null) {
                connection.send(messages.clock(clock, connection.viewer()));
            }
        }
    }

    @Override
    public void publish(UUID gameBundleId, Publication publication) {
        // a viewer's frames are built once, and written to JSON once, however many tabs he has open
        val written = new IdentityHashMap<Frames, List<String>>();
        for (val connection : games.getOrDefault(gameBundleId, Set.of())) {
            if (connection.viewer() == null) {
                continue; // the room only
            }
            publication.forViewer(connection.viewer())
                    .map(frames -> written.computeIfAbsent(frames, messages::of))
                    .ifPresent(json -> json.forEach(connection::send));
        }
    }
}
