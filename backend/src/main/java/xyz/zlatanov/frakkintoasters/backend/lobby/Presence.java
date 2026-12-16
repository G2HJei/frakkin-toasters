package xyz.zlatanov.frakkintoasters.backend.lobby;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A user is there while he has a connection to the game, in its lobby as at its table. Kept in memory: after a restart
 * everyone is away until he is back, and was never seen.
 */
@Component
@RequiredArgsConstructor
public class Presence {

    private final ObjectProvider<ProjectionSink> sinks;
    private final ApplicationEventPublisher      events;

    // A week outlives the wait of any game (the cleanup deletes one that rests for 2 days), so who is forgotten was last
    // seen before whatever he would be told of.
    private final Cache<Key, Seen> seen = Caffeine.newBuilder().expireAfterAccess(Duration.ofDays(7)).build();

    private record Key(UUID gameBundleId, UUID userId) {
    }

    /**
     * @param toldOfChat a notification of the game's chat went out to him since
     */
    private record Seen(Instant at, boolean toldOfChat) {
    }

    /**
     * An application event: the user's last connection to the game closed. A listener only queues what it does, as the
     * close may run in the thread of a command.
     */
    public record Left(UUID gameBundleId, UUID userId) {
    }

    public Set<UUID> online(UUID gameBundleId) {
        return sinks.getIfAvailable(() -> ProjectionSink.NONE).connected(gameBundleId);
    }

    public void seen(UUID gameBundleId, UUID userId, Instant at) {
        // one of his tabs may close as silent after he opened another: the later time stays
        seen.asMap().merge(new Key(gameBundleId, userId), new Seen(at, false),
                (before, now) -> new Seen(before.at().isAfter(now.at()) ? before.at() : now.at(), false));
    }

    public void left(UUID gameBundleId, UUID userId) {
        events.publishEvent(new Left(gameBundleId, userId));
    }

    /**
     * @return when he last had the game open, the epoch when he didn't since the server started
     */
    public Instant lastSeen(UUID gameBundleId, UUID userId) {
        val last = seen.getIfPresent(new Key(gameBundleId, userId));
        return last == null ? Instant.EPOCH : last.at();
    }

    /**
     * One notification of the game's chat goes out to him until he opens the game again.
     *
     * @return whether it is this one
     */
    public boolean claimChat(UUID gameBundleId, UUID userId) {
        val claimed = new AtomicBoolean();
        seen.asMap().compute(new Key(gameBundleId, userId), (ignored, last) -> {
            claimed.set(last == null || !last.toldOfChat());
            return new Seen(last == null ? Instant.EPOCH : last.at(), true);
        });
        return claimed.get();
    }

    // it went out on no channel after all: the next line may tell him
    public void releaseChat(UUID gameBundleId, UUID userId) {
        seen.asMap().computeIfPresent(new Key(gameBundleId, userId), (ignored, last) -> new Seen(last.at(), false));
    }
}
