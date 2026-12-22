package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * How long each person took to respond in a play-by-email game, added up in the transaction that ends it, so a user's
 * page reads no journal.
 */
@Repository
@RequiredArgsConstructor
public class ResponseTimes {

    private final JdbcClient jdbc;

    private record Holder(int seat, UUID userId, boolean bot, Instant since) {
    }

    private record Total(int responses, long waitedSeconds) {

        Total plus(Total other) {
            return new Total(responses + other.responses, waitedSeconds + other.waitedSeconds);
        }
    }

    void record(UUID gameBundleId, List<Response> responses) {
        val holders = holders(gameBundleId);
        val totals = new HashMap<UUID, Total>();
        for (val response : responses) {
            holderAt(holders, response).filter(holder -> !holder.bot()).ifPresent(holder -> {
                // who takes a seat the game waits for didn't keep it waiting before
                val asked = holder.since().isAfter(response.asked()) ? holder.since() : response.asked();
                totals.merge(holder.userId(), new Total(1, Duration.between(asked, response.answered()).toSeconds()),
                        Total::plus);
            });
        }
        totals.forEach((user, total) -> jdbc.sql("""
                        INSERT INTO response_time (game_bundle_id, user_id, responses, waited_seconds)
                        VALUES (:game, :user, :responses, :waited)""")
                .param("game", gameBundleId)
                .param("user", user)
                .param("responses", total.responses())
                .param("waited", total.waitedSeconds())
                .update());
    }

    private static Optional<Holder> holderAt(List<Holder> holders, Response response) {
        return holders.stream()
                .filter(holder -> holder.seat() == response.seat() && !holder.since().isAfter(response.answered()))
                .reduce((earlier, later) -> later);
    }

    // To the second, as the journal's times are, or who answers in the second he sat down would come after his answer.
    private List<Holder> holders(UUID gameBundleId) {
        return jdbc.sql("""
                        SELECT h.player_number, h.user_id, u.bot IS NOT NULL AS bot, h.since
                        FROM seat_holder h JOIN app_user u ON u.id = h.user_id
                        WHERE h.game_bundle_id = :game
                        ORDER BY h.since""")
                .param("game", gameBundleId)
                .query((row, ignored) -> new Holder(row.getInt("player_number"), row.getObject("user_id", UUID.class),
                        row.getBoolean("bot"), row.getTimestamp("since").toInstant().truncatedTo(ChronoUnit.SECONDS)))
                .list();
    }
}
