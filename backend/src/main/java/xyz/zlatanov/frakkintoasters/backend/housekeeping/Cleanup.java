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

/**
 * Deletes the games nobody will play: a lobby that didn't start within two days (a cancelled one too), and a sandbox
 * that is finished or had no move for a day. A sandbox goes only while nobody has it open, so its user can look at its
 * end, and never once someone reported a problem from it: the report needs its journal.
 * <p>
 * Once the app has started, so after each deploy, it retires the games of an older journal format, which this version
 * can't play: a lobby that hasn't started goes (its game couldn't be restored once started), a running game is
 * abandoned, which frees its seats. Only older ones: a deploy that fails starts the previous version again, which leaves
 * the newer games alone.
 */
@Slf4j
@Component
public class Cleanup {

    // A lobby has no player count until it starts, which sets it in the transaction that locks its row: a lobby that
    // starts meanwhile is never deleted.
    private static final String EXPIRED_LOBBY = """
            mode = 'STANDARD' AND player_count IS NULL AND (status = 'LOBBY' OR end_reason = 'CANCELLED')
            AND created_at < :before""";
    // every move updates the summary, and with it updated_at
    private static final String DONE_SANDBOX  = """
            mode = 'SANDBOX' AND (status = 'FINISHED' OR updated_at < :before)
            AND NOT EXISTS (SELECT 1 FROM problem_report r WHERE r.game_bundle_id = game_bundle.id)""";
    // a sandbox has no player count either: it starts in the transaction after the one that created it
    private static final String OLDER_LOBBY   = """
            format_version < :version AND player_count IS NULL AND (status = 'LOBBY' OR end_reason = 'CANCELLED')""";
    private static final String OLDER_RUNNING = "format_version < :version AND status = 'RUNNING'";

    private final JdbcClient                jdbc;
    private final GameBundles               bundles;
    private final GameSessions              sessions;
    private final Presence                  presence;
    private final ApplicationEventPublisher events;
    private final Duration                  lobbyAge;
    private final Duration                  sandboxRest;
    private final boolean                   onStart;

    public Cleanup(JdbcClient jdbc, GameBundles bundles, GameSessions sessions, Presence presence,
                   ApplicationEventPublisher events,
                   @Value("${frakkin.lobby-age:48h}") Duration lobbyAge,
                   @Value("${frakkin.sandbox-rest:24h}") Duration sandboxRest,
                   @Value("${frakkin.cleanup-on-start:true}") boolean onStart) {
        this.jdbc = jdbc;
        this.bundles = bundles;
        this.sessions = sessions;
        this.presence = presence;
        this.events = events;
        this.lobbyAge = lobbyAge;
        this.sandboxRest = sandboxRest;
        this.onStart = onStart;
    }

    @Scheduled(cron = "${frakkin.cleanup-cron:0 */5 * * * *}")
    public void sweep() {
        val now = Instant.now();
        val lobbies = delete(EXPIRED_LOBBY, before(now.minus(lobbyAge)), false);
        val sandboxes = delete(DONE_SANDBOX, before(now.minus(sandboxRest)), true);
        if (lobbies + sandboxes > 0) {
            log.info("Deleted {} lobbies that didn't start and {} sandboxes that were done with", lobbies, sandboxes);
        }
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
        val version = Map.<String, Object>of("version", JournalCodec.FORMAT_VERSION);
        val lobbies = delete(OLDER_LOBBY, version, false);
        int abandoned = 0;
        for (val id : candidates(OLDER_RUNNING, version)) {
            try {
                sessions.abandon(id);
                events.publishEvent(new RoomChanged(id));
                abandoned++;
            } catch (RuntimeException e) {
                log.warn("Game {} couldn't be abandoned", id, e);
            }
        }
        if (lobbies + abandoned > 0) {
            log.info("Deleted {} lobbies and abandoned {} running games of a format older than {}", lobbies, abandoned,
                    JournalCodec.FORMAT_VERSION);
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
