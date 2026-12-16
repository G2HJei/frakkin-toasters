package xyz.zlatanov.frakkintoasters.backend.chat;

import lombok.val;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameMode;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One chat for everyone at the table, players and observers: no private messages, the rules forbid them. It starts in
 * the game's lobby and goes on at the table.
 */
@Service
public class Chat {

    public static final int MAX_LENGTH = 500;
    public static final int HISTORY    = 300;
    static final int        BURST      = 5;
    static final Duration   WINDOW     = Duration.ofSeconds(10);

    private final JdbcClient                  jdbc;
    private final GameBundles                 bundles;
    private final Participants                participants;
    private final Clock                       clock;
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();

    /**
     * Its writer only by id: the room names the users in the game, the {@link ChatLog} the writers of its lines. An admin
     * line is the site's own: no user wrote it, so it has no {@code userId} and no seat. A seat line is the site's too,
     * with {@code seatChange}: its user took the seat or left it (a lobby's line names no seat), and the page words it
     * from that, without text.
     */
    public record ChatLine(long id, String userId, Integer playerNumber, String text, String at, boolean admin,
                           SeatChange seatChange) {
    }

    /**
     * How a seat changed hands, which a seat line tells: a person or a bot took it, or left it and why. An observer's
     * coming and going changes no seat.
     */
    public enum SeatChange {
        TOOK,
        LEFT,
        VOTED_OUT,
        KICKED,
        BANNED,
        // the host took a bot out of its seat
        REMOVED
    }

    /**
     * @param names the name of each user who wrote one of the messages, by id, once: a user who left the game is in no
     *              room
     */
    public record ChatLog(List<ChatLine> messages, Map<String, String> names) {

        public static final ChatLog EMPTY = new ChatLog(List.of(), Map.of());
    }

    private record Written(ChatLine line, String name) {
    }

    /**
     * An application event: the site posted a line, which every connection that reads the chat gets.
     */
    public record Posted(UUID gameBundleId, ChatLine line) {
    }

    /**
     * An application event: a person wrote a line, which the tables have. A listener only queues what it does.
     */
    public record Said(UUID gameBundleId, ChatLine line) {
    }

    public static final class Refused extends RuntimeException {

        public Refused(String message) {
            super(message);
        }
    }

    @Autowired
    public Chat(JdbcClient jdbc, GameBundles bundles, Participants participants) {
        this(jdbc, bundles, participants, Clock.systemUTC());
    }

    Chat(JdbcClient jdbc, GameBundles bundles, Participants participants, Clock clock) {
        this.jdbc = jdbc;
        this.bundles = bundles;
        this.participants = participants;
        this.clock = clock;
    }

    public static boolean reads(Viewer viewer) {
        return !(viewer instanceof Viewer.Sandbox) && !(viewer instanceof Viewer.SandboxObserver);
    }

    public ChatLine post(UUID gameBundleId, UUID userId, String text) {
        val bundle = bundles.find(gameBundleId).orElseThrow(() -> new Refused("No such game"));
        if (bundle.mode() == GameMode.SANDBOX) {
            throw new Refused("A sandbox has no chat");
        }
        val participant = participants.find(gameBundleId, userId)
                .orElseThrow(() -> new Refused("Only the players and observers of the game write in its chat"));
        val message = text == null ? "" : text.strip();
        if (message.isEmpty()) {
            throw new Refused("The message is empty");
        }
        if (message.length() > MAX_LENGTH) {
            throw new Refused("A message has at most " + MAX_LENGTH + " characters");
        }
        throttle(gameBundleId, userId);
        val at = clock.instant();
        val id = jdbc.sql("""
                        INSERT INTO chat_message (game_bundle_id, user_id, player_number, text, created_at)
                        VALUES (:game, :user, :seat, :text, :at)
                        RETURNING id""")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("seat", participant.playerNumber())
                .param("text", message)
                .param("at", Timestamp.from(at))
                .query(Long.class)
                .single();
        return new ChatLine(id, userId.toString(), participant.playerNumber(), message, at.toString(), false, null);
    }

    /**
     * Posts an admin line, which the page shows under the site's name as the play page's chat has them; its caller tells
     * the tables.
     */
    public ChatLine announce(UUID gameBundleId, String text) {
        val at = clock.instant();
        val id = jdbc.sql("""
                        INSERT INTO chat_message (game_bundle_id, text, created_at)
                        VALUES (:game, :text, :at)
                        RETURNING id""")
                .param("game", gameBundleId)
                .param("text", text)
                .param("at", Timestamp.from(at))
                .query(Long.class)
                .single();
        return new ChatLine(id, null, null, text, at.toString(), true, null);
    }

    /**
     * Posts a seat line, in the transaction of the change it tells; its caller tells the tables once that is committed.
     *
     * @param playerNumber the running game's seat; none in a lobby, whose seats the start closes up
     */
    public ChatLine seatChanged(UUID gameBundleId, UUID userId, Integer playerNumber, SeatChange change) {
        val at = clock.instant();
        val id = jdbc.sql("""
                        INSERT INTO chat_message (game_bundle_id, user_id, player_number, text, seat_change, created_at)
                        VALUES (:game, :user, :seat, '', :change, :at)
                        RETURNING id""")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("seat", playerNumber)
                .param("change", change.name())
                .param("at", Timestamp.from(at))
                .query(Long.class)
                .single();
        return new ChatLine(id, userId.toString(), playerNumber, "", at.toString(), false, change);
    }

    public ChatLog history(UUID gameBundleId) {
        val written = jdbc.sql("""
                        SELECT * FROM (
                            SELECT c.*, u.name FROM chat_message c LEFT JOIN app_user u ON u.id = c.user_id
                            WHERE c.game_bundle_id = :game
                            ORDER BY c.id DESC LIMIT :limit) last
                        ORDER BY id""")
                .param("game", gameBundleId)
                .param("limit", HISTORY)
                .query((row, ignored) -> {
                    val userId = row.getObject("user_id", UUID.class);
                    val change = row.getString("seat_change");
                    return new Written(new ChatLine(row.getLong("id"), userId == null ? null : userId.toString(),
                            (Integer) row.getObject("player_number"), row.getString("text"),
                            row.getTimestamp("created_at").toInstant().toString(), userId == null,
                            change == null ? null : SeatChange.valueOf(change)),
                            row.getString("name"));
                })
                .list();
        val names = new LinkedHashMap<String, String>();
        written.stream()
                .filter(one -> one.line().userId() != null)
                .forEach(one -> names.put(one.line().userId(), one.name()));
        return new ChatLog(written.stream().map(Written::line).toList(), names);
    }

    private void throttle(UUID gameBundleId, UUID userId) {
        val now = clock.instant();
        val times = recent.computeIfAbsent(gameBundleId + ":" + userId, ignored -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() >= BURST) {
                throw new Refused("Slow down: at most " + BURST + " messages in " + WINDOW.toSeconds() + " seconds");
            }
            times.addLast(now);
        }
    }
}
