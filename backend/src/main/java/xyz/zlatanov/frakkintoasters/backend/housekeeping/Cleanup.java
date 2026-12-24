package xyz.zlatanov.frakkintoasters.backend.housekeeping;

import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.game.RoomChanged;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Presence;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Deletes the games nobody will play: a lobby that didn't start within two days (a canceled one too), a running game
 * that had no move for seven days (a problem reported from it goes with it), and a sandbox that is finished or had no
 * move for a day. A sandbox goes only while nobody has it open, so its user can look at its end, and never once someone
 * reported a problem from it: the report needs its journal. A lobby's and a running game's chat say so once, an admin
 * line, when they have less than a day left; a move gives the game seven days again, and a warning again after the first.
 * Each sweep also drops from memory the ended games and sandboxes nobody has open (GameSessions.release), which a
 * closing connection doesn't: one ended or was read meanwhile.
 * <p>
 * Once the app has started, so after each deploy, it abandons the running games of an older journal format, which this
 * version can't play, so their seats are free. A lobby has no format until its start writes the journal, so it stays.
 * Only older ones: a deploy that fails starts the previous version again, which leaves the newer games alone.
 */
@Slf4j
@Component
public class Cleanup {

    // A lobby has no player count until it starts, which sets it in the transaction that locks its row: a lobby that
    // starts meanwhile is never deleted.
    private static final String EXPIRED_LOBBY = """
            mode = 'STANDARD' AND player_count IS NULL AND (status = 'LOBBY' OR end_reason = 'CANCELLED')
            AND created_at < :before""";
    // An open lobby: a canceled one can't start. The warning is the only admin line a lobby's chat gets.
    private static final String EXPIRING_LOBBY = """
            mode = 'STANDARD' AND player_count IS NULL AND status = 'LOBBY' AND created_at < :before
            AND NOT EXISTS (SELECT 1 FROM chat_message c WHERE c.game_bundle_id = game_bundle.id AND c.user_id IS NULL)""";
    static final Duration       WARN_BEFORE    = Duration.ofHours(24);
    // every move updates the summary, and with it updated_at (choosing cards ahead or setting a toggle is none);
    // so does a seat that changes hands, which gives its new player the time too
    private static final String RESTING_GAME   = "mode = 'STANDARD' AND status = 'RUNNING' AND updated_at < :before";
    // Warned once since its last move. A warning that came before it was due came with a move at the same time, as the
    // lobby's came before the start: it doesn't count.
    private static final String EXPIRING_GAME  = RESTING_GAME + "\n" + """
            AND NOT EXISTS (SELECT 1 FROM chat_message c WHERE c.game_bundle_id = game_bundle.id AND c.user_id IS NULL
                            AND c.created_at >= game_bundle.updated_at + make_interval(secs => :quiet))""";
    private static final String DONE_SANDBOX  = """
            mode = 'SANDBOX' AND (status = 'FINISHED' OR updated_at < :before)
            AND NOT EXISTS (SELECT 1 FROM problem_report r WHERE r.game_bundle_id = game_bundle.id)""";
    private static final String OLDER_RUNNING = "format_version < :version AND status = 'RUNNING'";

    private final JdbcClient                jdbc;
    private final GameBundles               bundles;
    private final GameSessions              sessions;
    private final Presence                  presence;
    private final Chat                      chat;
    private final ApplicationEventPublisher events;
    private final Duration                  lobbyAge;
    private final Duration                  gameRest;
    private final Duration                  sandboxRest;
    private final boolean                   onStart;

    public Cleanup(JdbcClient jdbc, GameBundles bundles, GameSessions sessions, Presence presence, Chat chat,
                   ApplicationEventPublisher events,
                   @Value("${frakkin.lobby-age:48h}") Duration lobbyAge,
                   @Value("${frakkin.game-rest:7d}") Duration gameRest,
                   @Value("${frakkin.sandbox-rest:24h}") Duration sandboxRest,
                   @Value("${frakkin.cleanup-on-start:true}") boolean onStart) {
        this.jdbc = jdbc;
        this.bundles = bundles;
        this.sessions = sessions;
        this.presence = presence;
        this.chat = chat;
        this.events = events;
        this.lobbyAge = lobbyAge;
        this.gameRest = gameRest;
        this.sandboxRest = sandboxRest;
        this.onStart = onStart;
    }

    @Scheduled(cron = "${frakkin.cleanup-cron:0 */5 * * * *}")
    public void sweep() {
        val now = Instant.now();
        val lobbies = delete(EXPIRED_LOBBY, before(now.minus(lobbyAge)), false);
        val games = delete(RESTING_GAME, before(now.minus(gameRest)), false);
        val sandboxes = delete(DONE_SANDBOX, before(now.minus(sandboxRest)), true);
        if (lobbies + games + sandboxes > 0) {
            log.info("Deleted {} lobbies that didn't start, {} games without a move for {} and {} sandboxes that were done "
                    + "with", lobbies, games, gameRest, sandboxes);
        }
        // after the deletes, so a game that goes now isn't warned first
        val warnedLobbies = warn(EXPIRING_LOBBY, before(now.minus(lobbyAge.minus(WARN_BEFORE))), "created_at", lobbyAge,
                Cleanup::lobbyWarning, now);
        val quiet = gameRest.minus(WARN_BEFORE);
        val warnedGames = warn(EXPIRING_GAME, Map.of("before", Timestamp.from(now.minus(quiet)), "quiet", quiet.toSeconds()),
                "updated_at", gameRest, Cleanup::gameWarning, now);
        if (warnedLobbies + warnedGames > 0) {
            log.info("Warned {} lobbies and {} games that they are deleted within {}", warnedLobbies, warnedGames,
                    WARN_BEFORE);
        }
        sessions.releaseAll();
    }

    /**
     * @param since the column the game's time runs from
     * @param after how long after it the game goes
     */
    private int warn(String condition, Map<String, Object> params, String since, Duration after,
                     Function<Duration, String> warning, Instant now) {
        int warned = 0;
        val games = jdbc.sql("SELECT id, " + since + " FROM game_bundle WHERE " + condition)
                .params(params)
                .query((row, ignored) -> Map.entry(row.getObject("id", UUID.class), row.getTimestamp(since).toInstant()))
                .list();
        for (val game : games) {
            try {
                val line = chat.announce(game.getKey(), warning.apply(Duration.between(now, game.getValue().plus(after))));
                events.publishEvent(new Chat.Posted(game.getKey(), line));
                warned++;
            } catch (RuntimeException e) {
                log.warn("Game {} couldn't be warned of its deletion", game.getKey(), e);
            }
        }
        return warned;
    }

    static String lobbyWarning(Duration left) {
        return "This lobby will be deleted in less than " + hours(left) + " if its game hasn't started by then.";
    }

    static String gameWarning(Duration left) {
        return "This game will be deleted in less than " + hours(left) + " if no move is made by then.";
    }

    // "less than" the next whole hour, as the sweep runs every few minutes
    private static String hours(Duration left) {
        val hours = Math.max(1, left.toHours() + 1);
        return hours + (hours == 1 ? " hour" : " hours");
    }

    // A failure here mustn't stop the app: each game is on its own, and the next start tries again.
    @EventListener(ApplicationReadyEvent.class)
    public void started() {
        if (!onStart) {
            return;
        }
        try {
            retireOlderFormats();
        } catch (RuntimeException e) {
            log.warn("The cleanup after the start failed", e);
        }
    }

    public void retireOlderFormats() {
        int abandoned = 0;
        for (val id : candidates(OLDER_RUNNING, Map.<String, Object>of("version", JournalCodec.FORMAT_VERSION))) {
            try {
                sessions.abandon(id);
                events.publishEvent(new RoomChanged(id));
                abandoned++;
            } catch (RuntimeException e) {
                log.warn("Game {} couldn't be abandoned", id, e);
            }
        }
        if (abandoned > 0) {
            log.info("Abandoned {} running games of a format older than {}", abandoned, JournalCodec.FORMAT_VERSION);
        }
    }

    private static Map<String, Object> before(Instant before) {
        return Map.of("before", Timestamp.from(before));
    }

    // Checked again under the game's lock, in the transaction that deletes it: a move or a start may have come meanwhile.
    private int delete(String condition, Map<String, Object> params, boolean whileNobodyHasItOpen) {
        int deleted = 0;
        for (val id : candidates(condition, params)) {
            if (whileNobodyHasItOpen && !presence.online(id).isEmpty()) {
                continue;
            }
            try {
                val rematchOf = rematchOf(id);
                val done = sessions.delete(id, () -> {
                    if (!stillToDelete(id, condition, params)) {
                        return false;
                    }
                    bundles.delete(id);
                    return true;
                });
                if (done) {
                    deleted++;
                    // the finished game's table offers a new rematch
                    rematchOf.forEach(game -> events.publishEvent(new RoomChanged(game)));
                }
            } catch (RuntimeException e) {
                log.warn("Game {} couldn't be deleted", id, e);
            }
        }
        return deleted;
    }

    private List<UUID> candidates(String condition, Map<String, Object> params) {
        return jdbc.sql("SELECT id FROM game_bundle WHERE " + condition)
                .params(params)
                .query(UUID.class)
                .list();
    }

    private boolean stillToDelete(UUID id, String condition, Map<String, Object> params) {
        return jdbc.sql("SELECT id FROM game_bundle WHERE id = :id AND " + condition + " FOR UPDATE")
                .param("id", id)
                .params(params)
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    private List<UUID> rematchOf(UUID id) {
        return jdbc.sql("SELECT id FROM game_bundle WHERE rematch_id = :id")
                .param("id", id)
                .query(UUID.class)
                .list();
    }
}
