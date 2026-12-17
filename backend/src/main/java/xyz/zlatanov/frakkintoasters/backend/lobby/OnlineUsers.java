package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.user.Users;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who is on the site: whoever asked for the play page's games a moment ago, or has a game open. The page asks for them
 * every few seconds anyway, so this takes no request, socket or row of its own. The list is the same for everyone, so
 * one query of the names answers all who ask within {@link #FRESH}.
 */
@Component
public class OnlineUsers {

    // a hidden tab stops asking: as long as a silent socket keeps its user connected (frakkin.socket-silence)
    static final Duration AWAY_AFTER = Duration.ofMinutes(1);
    static final Duration FRESH      = Duration.ofSeconds(5);

    private final Presence           presence;
    private final Users              users;
    private final Clock              clock;
    private final Map<UUID, Instant> asked  = new HashMap<>();
    private       List<Users.Listed> online = List.of();
    private       Instant            readAt = Instant.MIN;

    @Autowired
    public OnlineUsers(Presence presence, Users users) {
        this(presence, users, Clock.systemUTC());
    }

    OnlineUsers(Presence presence, Users users, Clock clock) {
        this.presence = presence;
        this.users = users;
        this.clock = clock;
    }

    /**
     * @return everyone online, by name, the user who asks always among them
     */
    public synchronized List<Users.Listed> askedBy(UUID userId) {
        val now = clock.instant();
        val came = asked.put(userId, now) == null;
        if (came || !now.isBefore(readAt.plus(FRESH))) {
            asked.values().removeIf(at -> at.isBefore(now.minus(AWAY_AFTER)));
            val ids = new HashSet<>(asked.keySet());
            ids.addAll(presence.online());
            online = users.list(ids);
            readAt = now;
        }
        return online;
    }
}
