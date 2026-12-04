package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink;

import java.util.Set;
import java.util.UUID;

/**
 * A user is there while he has a connection to the game, in its lobby as at its table. Kept in memory: after a restart
 * everyone is away until he is back.
 */
@Component
@RequiredArgsConstructor
public class Presence {

    private final ObjectProvider<ProjectionSink> sinks;

    public Set<UUID> online(UUID gameBundleId) {
        return sinks.getIfAvailable(() -> ProjectionSink.NONE).connected(gameBundleId);
    }
}
