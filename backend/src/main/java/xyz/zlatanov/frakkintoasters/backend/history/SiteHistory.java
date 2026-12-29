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
 * The games of the whole site: the last one played to its end, which the play page shows everyone.
 */
@Repository
@RequiredArgsConstructor
public class SiteHistory {

    /**
     * @param seats each seat with its holder at the end, if any
     */
    public record LastGame(UUID id, String name, ObjectiveCard objective, Team winnerTeam, int turn,
                           Integer playerCount,
                           Instant endedAt, List<Seat> seats) {
    }

    /**
     * @param userId    none for a seat that was vacant at the end
     * @param character none for a game of an older format, which has no {@code seat_result}
     * @param eliminated whether the Trial eliminated its player, whose last character it then is
     */
    public record Seat(int playerNumber, UUID userId, String name, Character character, boolean eliminated, Boolean won,
                       Boolean cylon) {
    }

    private final JdbcClient jdbc;

    public Optional<LastGame> lastGame() {
        return jdbc.sql("""
                        SELECT id, name, objective, winner_team, turn, player_count, ended_at FROM game_bundle
                        WHERE mode = 'STANDARD' AND status = 'FINISHED' AND end_reason = 'WON'
                        ORDER BY ended_at DESC NULLS LAST, id
                        LIMIT 1""")
                .query((row, ignored) -> {
                    val id = row.getObject("id", UUID.class);
                    val winner = row.getString("winner_team");
                    return new LastGame(id, row.getString("name"), ObjectiveCard.valueOf(row.getString("objective")),
                            winner == null ? null : Team.valueOf(winner), row.getInt("turn"),
                            (Integer) row.getObject("player_count"), instant(row.getTimestamp("ended_at")), seats(id));
                })
                .optional();
    }

    // a seat's result and its holder at the end: either may be missing (an older format; a seat left vacant)
    private List<Seat> seats(UUID gameBundleId) {
        return jdbc.sql("""
                        SELECT coalesce(r.player_number, p.player_number) AS seat, p.user_id, u.name, r.character,
                               r.eliminated, r.won, r.cylon
                        FROM (SELECT * FROM seat_result WHERE game_bundle_id = :game) r
                        FULL JOIN (SELECT * FROM participant WHERE game_bundle_id = :game AND player_number IS NOT NULL) p
                             ON p.player_number = r.player_number
                        LEFT JOIN app_user u ON u.id = p.user_id
                        ORDER BY seat""")
                .param("game", gameBundleId)
                .query((row, ignored) -> {
                    val character = row.getString("character");
                    return new Seat(row.getInt("seat"), row.getObject("user_id", UUID.class), row.getString("name"),
                            character == null ? null : Character.valueOf(character), row.getBoolean("eliminated"),
                            (Boolean) row.getObject("won"), (Boolean) row.getObject("cylon"));
                })
                .list();
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
