package xyz.zlatanov.frakkintoasters.backend.chat;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.ChatLine;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.SeatChange;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The rows of the games' chats.
 */
@Repository
@RequiredArgsConstructor
public class ChatMessages {

    // of the rows c, with their writers
    private static final String WRITTEN = """
            SELECT c.*, u.name AS writer, u.bot IS NOT NULL AND c.seat_change IS NULL AS by_bot
            FROM c LEFT JOIN app_user u ON u.id = c.user_id
            ORDER BY c.id""";

    private final JdbcClient jdbc;

    /**
     * @param writer   his name, {@code null} for an admin line
     * @param sequence how many entries the journal had when the line was said: {@code null} outside a running game, and
     *                 once an undo went back past it
     */
    public record Stored(ChatLine line, String writer, Integer sequence) {
    }

    Stored add(UUID gameBundleId, UUID userId, Integer playerNumber, String text, Instant at, Integer sequence,
               boolean understood) {
        return jdbc.sql("""
                        WITH c AS (
                            INSERT INTO chat_message (game_bundle_id, user_id, player_number, text, created_at, sequence,
                                                      understood)
                            VALUES (:game, :user, :seat, :text, :at, :sequence, :understood)
                            RETURNING *)
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("user", userId)
                .param("seat", playerNumber)
                .param("text", text)
                .param("at", Timestamp.from(at))
                .param("sequence", sequence)
                .param("understood", understood)
                .query(ChatMessages::stored)
                .single();
    }

    /**
     * @return none once the bot holds the seat no more: what it said would bind whoever took it
     */
    Optional<Stored> addOfBot(UUID gameBundleId, UUID botId, int playerNumber, String text, Instant at, int sequence) {
        return jdbc.sql("""
                        WITH c AS (
                            INSERT INTO chat_message (game_bundle_id, user_id, player_number, text, created_at, sequence,
                                                      understood)
                            SELECT p.game_bundle_id, p.user_id, p.player_number, :text, :at, :sequence, true FROM participant p
                            WHERE p.game_bundle_id = :game AND p.user_id = :bot AND p.player_number = :seat
                            RETURNING *)
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("bot", botId)
                .param("seat", playerNumber)
                .param("text", text)
                .param("at", Timestamp.from(at))
                .param("sequence", sequence)
                .query(ChatMessages::stored)
                .optional();
    }

    Stored addOfSite(UUID gameBundleId, String text, Instant at) {
        return jdbc.sql("""
                        WITH c AS (
                            INSERT INTO chat_message (game_bundle_id, text, created_at) VALUES (:game, :text, :at)
                            RETURNING *)
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("text", text)
                .param("at", Timestamp.from(at))
                .query(ChatMessages::stored)
                .single();
    }

    // Its sequence comes from the stored entries: the change's transaction holds the game's row, so it can't wait for
    // the game's lock.
    Stored addSeatChange(UUID gameBundleId, UUID userId, Integer playerNumber, SeatChange change, Instant at) {
        return jdbc.sql("""
                        WITH c AS (
                            INSERT INTO chat_message (game_bundle_id, user_id, player_number, text, seat_change, created_at,
                                                      sequence)
                            VALUES (:game, :user, :seat, '', :change, :at,
                                    (SELECT max(j.sequence) FROM journal_entry j WHERE j.game_bundle_id = :game))
                            RETURNING *)
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("user", userId)
                .param("seat", playerNumber)
                .param("change", change.name())
                .param("at", Timestamp.from(at))
                .query(ChatMessages::stored)
                .single();
    }

    /**
     * The game's last lines, the oldest first, with the bots' among them: those come on top, or they would push the
     * people's out.
     */
    List<Stored> last(UUID gameBundleId, int count) {
        return jdbc.sql("""
                        WITH people AS (
                            SELECT m.id FROM chat_message m LEFT JOIN app_user a ON a.id = m.user_id
                            WHERE m.game_bundle_id = :game AND (a.bot IS NULL OR m.seat_change IS NOT NULL)
                            ORDER BY m.id DESC LIMIT :count),
                        c AS (
                            SELECT * FROM chat_message
                            WHERE game_bundle_id = :game
                              AND ((SELECT count(*) FROM people) < :count OR id >= (SELECT min(id) FROM people)))
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("count", count)
                .query(ChatMessages::stored)
                .list();
    }

    /**
     * What the bots at the table hear: the lines of the seats said while the game ran, and the seats that changed hands.
     *
     * @param lastId the last line they heard, 0 for none
     */
    public List<Stored> saidAfter(UUID gameBundleId, long lastId) {
        return jdbc.sql("""
                        WITH c AS (
                            SELECT * FROM chat_message
                            WHERE game_bundle_id = :game AND id > :last AND player_number IS NOT NULL
                              AND sequence IS NOT NULL)
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("last", lastId)
                .query(ChatMessages::stored)
                .list();
    }

    /**
     * An undo went back past the lines said since: they were about moves that never came, so they lose their place. A
     * seat that changed hands stays changed, at the end of what is left.
     *
     * @param kept how many entries the journal keeps
     * @return the lines it changed
     */
    public List<Stored> undone(UUID gameBundleId, int kept) {
        return jdbc.sql("""
                        WITH c AS (
                            UPDATE chat_message SET sequence = CASE WHEN seat_change IS NOT NULL THEN CAST(:kept AS integer) END
                            WHERE game_bundle_id = :game AND sequence > :kept
                            RETURNING *)
                        """ + WRITTEN)
                .param("game", gameBundleId)
                .param("kept", kept)
                .query(ChatMessages::stored)
                .list();
    }

    private static Stored stored(ResultSet row, int ignored) throws SQLException {
        val userId = row.getObject("user_id", UUID.class);
        val change = row.getString("seat_change");
        val line = new ChatLine(row.getLong("id"), userId == null ? null : userId.toString(),
                (Integer) row.getObject("player_number"), row.getString("text"),
                row.getTimestamp("created_at").toInstant().toString(), userId == null, row.getBoolean("by_bot"),
                row.getBoolean("understood"), change == null ? null : SeatChange.valueOf(change), null);
        return new Stored(line, row.getString("writer"), (Integer) row.getObject("sequence"));
    }
}
