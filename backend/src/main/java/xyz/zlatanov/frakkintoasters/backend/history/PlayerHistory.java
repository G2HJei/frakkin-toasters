package xyz.zlatanov.frakkintoasters.backend.history;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The games a user plays and played: the running ones he holds a seat of, and the finished ones he held a seat of, never a
 * sandbox. The seat's character and result are read from {@code seat_result}, which the game writes as it goes, so nothing
 * is replayed.
 */
@Repository
@RequiredArgsConstructor
public class PlayerHistory {

    /**
     * @param heldToTheEnd whether he still held the seat when the game ended, rather than leaving it to someone else
     * @param character    the seat's at the end, none where it isn't known (a game of an older format), like the next two
     * @param eliminated   whether the Trial eliminated the seat's player, whose last character it then is
     * @param won          whether the seat was among the winners
     * @param cylon        whether the seat was a Cylon at the end
     */
    public record FinishedGame(UUID id, String name, ObjectiveCard objective, Team winnerTeam, int turn, Integer playerCount,
                               Instant endedAt, int playerNumber, boolean heldToTheEnd, Character character,
                               boolean eliminated, Boolean won, Boolean cylon) {
    }

    /**
     * @param character  the one his seat plays now, none before it picked one
     * @param eliminated whether the Trial eliminated him, whose last character it then is
     */
    public record OngoingGame(UUID id, String name, ObjectiveCard objective, int turn, Integer playerCount,
                              Instant startedAt, int playerNumber, Character character, boolean eliminated) {
    }

    private static final String ONGOING = """
            SELECT g.id, g.name, g.objective, g.turn, g.player_count, g.started_at, p.player_number, r.character,
                   r.eliminated
            FROM participant p
            JOIN game_bundle g ON g.id = p.game_bundle_id
            LEFT JOIN seat_result r ON r.game_bundle_id = g.id AND r.player_number = p.player_number
            WHERE p.user_id = :user AND p.player_number IS NOT NULL AND g.mode = 'STANDARD' AND g.status = 'RUNNING'
            ORDER BY g.updated_at DESC, g.id""";

    // A seat held at the end is the participant's (the games from before seat_holder have only that); otherwise his last
    // row of seat_holder: a user takes back only the seat he held.
    private static final String FINISHED = """
            SELECT g.id, g.name, g.objective, g.winner_team, g.turn, g.player_count, g.ended_at,
                   held.player_number, held.to_the_end, r.character, r.eliminated, r.won, r.cylon
            FROM (SELECT DISTINCT ON (game_bundle_id) game_bundle_id, player_number, to_the_end
                  FROM (SELECT game_bundle_id, player_number, true AS to_the_end,
                               CAST('infinity' AS timestamptz) AS since
                        FROM participant WHERE user_id = :user AND player_number IS NOT NULL
                        UNION ALL
                        SELECT game_bundle_id, player_number, until IS NULL, since
                        FROM seat_holder WHERE user_id = :user) seats
                  ORDER BY game_bundle_id, since DESC) held
            JOIN game_bundle g ON g.id = held.game_bundle_id
            LEFT JOIN seat_result r ON r.game_bundle_id = g.id AND r.player_number = held.player_number
            WHERE g.mode = 'STANDARD' AND g.status = 'FINISHED' AND g.end_reason = 'WON'
            ORDER BY g.ended_at DESC NULLS LAST, g.id
            LIMIT :limit""";

    // Over the responses, not the games: a game he hardly answered in weighs little.
    private static final String AVERAGE_RESPONSE = """
            SELECT CAST(round(sum(waited_seconds) / sum(responses)) AS bigint)
            FROM (SELECT t.waited_seconds, t.responses
                  FROM response_time t JOIN game_bundle g ON g.id = t.game_bundle_id
                  WHERE t.user_id = :user
                  ORDER BY g.ended_at DESC, g.id
                  LIMIT :games) played
            HAVING count(*) > 0""";

    private final JdbcClient jdbc;

    /**
     * The one moved last first. A user plays only so many games at once ({@code GameLimit}).
     */
    public List<OngoingGame> ongoing(UUID userId) {
        return jdbc.sql(ONGOING)
                .param("user", userId)
                .query((row, ignored) -> {
                    val character = row.getString("character");
                    return new OngoingGame(
                            row.getObject("id", UUID.class),
                            row.getString("name"),
                            ObjectiveCard.valueOf(row.getString("objective")),
                            row.getInt("turn"),
                            (Integer) row.getObject("player_count"),
                            instant(row.getTimestamp("started_at")),
                            row.getInt("player_number"),
                            character == null ? null : Character.valueOf(character),
                            row.getBoolean("eliminated"));
                })
                .list();
    }

    /**
     * The last ones first.
     */
    public List<FinishedGame> finished(UUID userId, int limit) {
        return jdbc.sql(FINISHED)
                .param("user", userId)
                .param("limit", limit)
                .query((row, ignored) -> {
                    val winner = row.getString("winner_team");
                    val character = row.getString("character");
                    return new FinishedGame(
                            row.getObject("id", UUID.class),
                            row.getString("name"),
                            ObjectiveCard.valueOf(row.getString("objective")),
                            winner == null ? null : Team.valueOf(winner),
                            row.getInt("turn"),
                            (Integer) row.getObject("player_count"),
                            instant(row.getTimestamp("ended_at")),
                            row.getInt("player_number"),
                            row.getBoolean("to_the_end"),
                            character == null ? null : Character.valueOf(character),
                            row.getBoolean("eliminated"),
                            (Boolean) row.getObject("won"),
                            (Boolean) row.getObject("cylon"));
                })
                .list();
    }

    /**
     * @param games how many of his last play-by-email games count, those {@code response_time} has
     */
    public Optional<Long> averageResponseSeconds(UUID userId, int games) {
        return jdbc.sql(AVERAGE_RESPONSE)
                .param("user", userId)
                .param("games", games)
                .query(Long.class)
                .optional();
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
