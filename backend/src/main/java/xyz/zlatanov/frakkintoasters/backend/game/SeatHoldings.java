package xyz.zlatanov.frakkintoasters.backend.game;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Who held each seat of a game, the earliest first. The times are to the second, as the journal's are, or what happens in
 * the second someone sat down would come before him.
 */
public record SeatHoldings(List<Holding> all) {

    /**
     * @param until none for who still holds it, or held it as the game ended
     */
    public record Holding(int seat, UUID userId, boolean bot, Instant since, Instant until) {
    }

    public static SeatHoldings of(JdbcClient jdbc, UUID gameBundleId) {
        return new SeatHoldings(jdbc.sql("""
                        SELECT h.player_number, h.user_id, u.bot IS NOT NULL AS bot, h.since, h.until
                        FROM seat_holder h JOIN app_user u ON u.id = h.user_id
                        WHERE h.game_bundle_id = :game
                        ORDER BY h.since""")
                .param("game", gameBundleId)
                .query((row, ignored) -> new Holding(row.getInt("player_number"), row.getObject("user_id", UUID.class),
                        row.getBoolean("bot"), seconds(row.getTimestamp("since")), seconds(row.getTimestamp("until"))))
                .list());
    }

    /**
     * @return the last one who sat down by then, whether he had left again or not
     */
    Optional<Holding> lastBy(int seat, Instant time) {
        return all.stream()
                .filter(holding -> holding.seat() == seat && !holding.since().isAfter(time))
                .reduce((earlier, later) -> later);
    }

    public Optional<Holding> at(int seat, Instant time) {
        return lastBy(seat, time).filter(holding -> holding.until() == null || !time.isAfter(holding.until()));
    }

    private static Instant seconds(Timestamp time) {
        return time == null ? null : time.toInstant().truncatedTo(ChronoUnit.SECONDS);
    }
}
