package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A user is there while he has a connection to the game, in its lobby as at its table: after a restart everyone is away
 * until he is back. When he was last there is in his participant's row, which outlives it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Presence {

    private final ObjectProvider<ProjectionSink> sinks;
    private final ApplicationEventPublisher      events;
    private final Participants                   participants;

    /**
     * An application event: the user's last connection to the game closed. A listener only queues what it does, as the
     * close may run in the thread of a command.
     */
    public record Left(UUID gameBundleId, UUID userId) {
    }

    public Set<UUID> online(UUID gameBundleId) {
        return sinks.getIfAvailable(() -> ProjectionSink.NONE).connected(gameBundleId);
    }

    /**
     * @return the users who have any game open
     */
    public Set<UUID> online() {
        return sinks.getIfAvailable(() -> ProjectionSink.NONE).connected();
    }

    /**
     * Keeps nothing for a user who isn't in the game, who only looks at it. A failure costs him an old time, never the
     * connection that opens or closes.
     */
    public void seen(UUID gameBundleId, UUID userId, Instant at) {
        try {
            participants.seen(gameBundleId, userId, at);
        } catch (DataAccessException e) {
            log.warn("When {} was last seen in game {} couldn't be stored", userId, gameBundleId, e);
        }
    }

    public void left(UUID gameBundleId, UUID userId) {
        events.publishEvent(new Left(gameBundleId, userId));
    }

    /**
     * @return when he last opened or closed the game, or got into it if he didn't since; empty when he isn't in it
     */
    public Optional<Instant> lastSeen(UUID gameBundleId, UUID userId) {
        return participants.lastSeen(gameBundleId, userId);
    }
}
