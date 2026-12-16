package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Who is told of a game: the people who hold its seats, while it runs. Never of a sandbox or a practice game, whose
 * other seats are bots, so nobody waits for its player.
 */
@Repository
@RequiredArgsConstructor
class Recipients {

    private static final String SEATED = """
            SELECT g.id AS game, g.name AS game_name, g.updated_at, p.player_number, p.notified_to_move, u.id, u.email,
                   u.notifications::text AS notifications
            FROM game_bundle g
            JOIN participant p ON p.game_bundle_id = g.id AND p.player_number IS NOT NULL
            JOIN app_user u ON u.id = p.user_id AND u.bot IS NULL
            WHERE g.status = 'RUNNING' AND g.mode = 'STANDARD' AND NOT g.practice
            """;

    private final JdbcClient jdbc;

    /**
     * @param toldToMove he was told that the game waits for him, and took no move since
     * @param movedAt    the game's last change
     */
    record Recipient(UUID gameBundleId, String gameName, int seat, UUID userId, String email,
                     NotificationSettings settings, boolean toldToMove, Instant movedAt) {
    }

    /**
     * @param writerId null for the site's own line
     */
    record Line(UUID writerId, String writer, String text, Instant at) {
    }

    List<Recipient> of(UUID gameBundleId) {
        return jdbc.sql(SEATED + "AND g.id = :game")
                .param("game", gameBundleId)
                .query(Recipients::recipient)
                .list();
    }

    /**
     * Whom the games ask, and who wasn't told yet: of one game, or of all when null.
     */
    List<Recipient> asked(UUID only) {
        return jdbc.sql(SEATED + """
                        AND p.player_number = ANY (g.waiting_for_player_numbers) AND NOT p.notified_to_move
                        AND (CAST(:only AS uuid) IS NULL OR g.id = :only)""")
                .param("only", only)
                .query(Recipients::recipient)
                .list();
    }

    Optional<Line> line(long id) {
        return jdbc.sql("""
                        SELECT c.user_id, u.name, c.text, c.created_at
                        FROM chat_message c LEFT JOIN app_user u ON u.id = c.user_id
                        WHERE c.id = :id""")
                .param("id", id)
                .query(Recipients::line)
                .optional();
    }

    // a seat line is no message: it tells who came and went
    Optional<Line> newestLine(UUID gameBundleId, UUID notBy) {
        return jdbc.sql("""
                        SELECT c.user_id, u.name, c.text, c.created_at
                        FROM chat_message c LEFT JOIN app_user u ON u.id = c.user_id
                        WHERE c.game_bundle_id = :game AND c.seat_change IS NULL AND c.user_id IS DISTINCT FROM :user
                        ORDER BY c.id DESC LIMIT 1""")
                .param("game", gameBundleId)
                .param("user", notBy)
                .query(Recipients::line)
                .optional();
    }

    private static Recipient recipient(ResultSet row, int ignored) throws SQLException {
        return new Recipient(row.getObject("game", UUID.class), row.getString("game_name"), row.getInt("player_number"),
                row.getObject("id", UUID.class), row.getString("email"),
                NotificationSettings.read(row.getString("notifications")), row.getBoolean("notified_to_move"),
                row.getTimestamp("updated_at").toInstant());
    }

    private static Line line(ResultSet row, int ignored) throws SQLException {
        return new Line(row.getObject("user_id", UUID.class), row.getString("name"), row.getString("text"),
                row.getTimestamp("created_at").toInstant());
    }
}
