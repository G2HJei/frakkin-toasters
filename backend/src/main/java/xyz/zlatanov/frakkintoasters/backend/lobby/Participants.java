package xyz.zlatanov.frakkintoasters.backend.lobby;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class Participants {

    private final JdbcClient jdbc;

    /**
     * @param bot its preset when the server plays it, null for a person
     */
    public record Participant(UUID userId, String name, Integer playerNumber, BotPreset bot) {

        public boolean isPlayer() {
            return playerNumber != null;
        }

        public boolean isPerson() {
            return bot == null;
        }
    }

    public List<Participant> of(UUID gameBundleId) {
        return jdbc.sql("""
                        SELECT p.user_id, u.name, p.player_number, u.bot
                        FROM participant p JOIN app_user u ON u.id = p.user_id
                        WHERE p.game_bundle_id = :game
                        ORDER BY p.player_number NULLS LAST, u.name""")
                .param("game", gameBundleId)
                .query((row, ignored) -> new Participant(row.getObject("user_id", UUID.class), row.getString("name"),
                        (Integer) row.getObject("player_number"),
                        row.getString("bot") == null ? null : BotPreset.valueOf(row.getString("bot"))))
                .list();
    }

    public Optional<Participant> find(UUID gameBundleId, UUID userId) {
        return of(gameBundleId).stream().filter(participant -> participant.userId().equals(userId)).findFirst();
    }

    /**
     * The row starts with the user's auto-pass defaults, which are his own in this game from then on.
     */
    public void add(UUID gameBundleId, UUID userId, Integer playerNumber) {
        jdbc.sql("""
                        INSERT INTO participant (game_bundle_id, user_id, player_number, auto_pass, last_seen_at)
                        SELECT :game, :user, :seat, auto_pass, :now FROM app_user WHERE id = :user""")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("seat", playerNumber)
                .param("now", Timestamp.from(Instant.now()))
                .update();
    }

    public void remove(UUID gameBundleId, UUID userId) {
        jdbc.sql("DELETE FROM participant WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", gameBundleId)
                .param("user", userId)
                .update();
    }

    public void seat(UUID gameBundleId, UUID userId, Integer playerNumber) {
        // whoever takes the seat is told anew that the game waits for him, and whoever leaves it starts as no Cylon
        jdbc.sql("""
                        UPDATE participant SET player_number = :seat, notified_to_move = false, notified_ahead = false,
                            starting_cylon = starting_cylon AND CAST(:seat AS integer) IS NOT NULL
                        WHERE game_bundle_id = :game AND user_id = :user""")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("seat", playerNumber)
                .update();
    }

    /**
     * @param playerNumber the seat whose player starts as a Cylon, the only one who does, or {@code null} for nobody
     */
    void startingCylon(UUID gameBundleId, Integer playerNumber) {
        jdbc.sql("""
                        UPDATE participant SET starting_cylon = COALESCE(player_number = CAST(:seat AS integer), false)
                        WHERE game_bundle_id = :game""")
                .param("game", gameBundleId)
                .param("seat", playerNumber)
                .update();
    }

    Optional<Integer> startingCylon(UUID gameBundleId) {
        return jdbc.sql("SELECT player_number FROM participant WHERE game_bundle_id = :game AND starting_cylon")
                .param("game", gameBundleId)
                .query(Integer.class)
                .optional();
    }

    // one of his tabs may close as silent after he opened another: the later time stays
    void seen(UUID gameBundleId, UUID userId, Instant at) {
        jdbc.sql("""
                        UPDATE participant SET last_seen_at = GREATEST(last_seen_at, :at)
                        WHERE game_bundle_id = :game AND user_id = :user""")
                .param("game", gameBundleId)
                .param("user", userId)
                .param("at", Timestamp.from(at))
                .update();
    }

    Optional<Instant> lastSeen(UUID gameBundleId, UUID userId) {
        return jdbc.sql("SELECT last_seen_at FROM participant WHERE game_bundle_id = :game AND user_id = :user")
                .param("game", gameBundleId)
                .param("user", userId)
                .query(Timestamp.class)
                .optional()
                .map(Timestamp::toInstant);
    }
}
