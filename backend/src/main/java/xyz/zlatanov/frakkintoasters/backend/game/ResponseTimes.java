package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * How long each person took to respond in a play-by-email game, added up in the transaction that ends it, so a user's
 * page reads no journal.
 */
@Repository
@RequiredArgsConstructor
public class ResponseTimes {

    private final JdbcClient jdbc;

    private record Total(int responses, long waitedSeconds) {

        Total plus(Total other) {
            return new Total(responses + other.responses, waitedSeconds + other.waitedSeconds);
        }
    }

    void record(UUID gameBundleId, List<Response> responses) {
        val holdings = SeatHoldings.of(jdbc, gameBundleId);
        val totals = new HashMap<UUID, Total>();
        for (val response : responses) {
            holdings.lastBy(response.seat(), response.answered()).filter(holder -> !holder.bot()).ifPresent(holder -> {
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
}
