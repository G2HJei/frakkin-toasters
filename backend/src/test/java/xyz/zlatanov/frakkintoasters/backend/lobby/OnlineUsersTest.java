package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.user.Users;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Nobody has a game open here: PresenceLiveTest has the connections.
class OnlineUsersTest extends BackendTest {

    @Autowired
    Presence presence;
    @Autowired
    Users    users;
    @Autowired
    Lobby    lobby;

    private final TestClock clock = new TestClock();
    private OnlineUsers     online;

    @BeforeEach
    void create() {
        online = new OnlineUsers(presence, users, clock);
    }

    @Test
    void whoAsksIsOnlineAtOnceAndUntilAMinuteAfterHeStops() {
        val roslin = createUser("Roslin");
        val adama = createUser("Adama");

        assertEquals(List.of(roslin), askedBy(roslin));
        assertEquals(List.of(adama, roslin), askedBy(adama), "by name");

        clock.advance(OnlineUsers.AWAY_AFTER);
        assertEquals(List.of(adama, roslin), askedBy(adama));
        clock.advance(OnlineUsers.FRESH);
        assertEquals(List.of(adama), askedBy(adama));
        assertEquals(List.of(adama, roslin), askedBy(roslin), "she is back");
    }

    // A new name shows that the names were read again.
    @Test
    void readsTheNamesOnceForEveryoneWhoAsksWithinAFewSeconds() {
        val adama = createUser("Adama");
        val roslin = createUser("Roslin");
        askedBy(adama);
        val before = online.askedBy(roslin);
        val renamed = "Laura " + roslin.toString().substring(0, 6);
        jdbc.sql("UPDATE app_user SET name = :name WHERE id = :id").param("name", renamed).param("id", roslin).update();

        clock.advance(OnlineUsers.FRESH.minusSeconds(1));
        assertEquals(before, online.askedBy(adama));
        assertEquals(before, online.askedBy(roslin));

        clock.advance(Duration.ofSeconds(1));
        assertTrue(online.askedBy(adama).contains(new Users.Listed(roslin, renamed)));
    }

    @Test
    void thePlayPagesGamesCarryWhoIsOnline() {
        val adama = createUser("Adama");
        val name = users.find(adama).orElseThrow().name();

        assertTrue(lobby.games(adama).online().contains(new Users.Listed(adama, name)));
    }

    private List<UUID> askedBy(UUID userId) {
        return online.askedBy(userId).stream().map(Users.Listed::id).toList();
    }

    private static final class TestClock extends Clock {

        private Instant now = Instant.parse("2026-12-17T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
