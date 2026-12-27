package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.statistics.GameTable.Shares;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.ObjectiveStatistics;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The statistics of each person ({@code app_user.statistics}) and of the whole site. What adds to them runs in the
 * transaction of what it counts, so no page reads a journal.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class StatisticsStore {

    private final JdbcClient   jdbc;
    private final JournalCodec codec;

    public Optional<GameTable> table(UUID gameBundleId) {
        return GameTable.of(jdbc, gameBundleId);
    }

    /**
     * Of a game that is abandoned or deleted before it was won. A lobby has no seats yet, so it adds nothing.
     */
    public void unfinished(UUID gameBundleId) {
        table(gameBundleId).map(GameTable::unfinished).ifPresent(this::add);
    }

    public void sandboxCreated(UUID userId, ObjectiveCard objective) {
        val created = Statistics.of(objective, new ObjectiveStatistics(1, null, null));
        add(new Shares(Map.of(userId, created), created));
    }

    /**
     * The rows are locked in the order of the ids and the site's last, or two games that end at once would wait for each
     * other. A reference to a user, like a new seat's, waits for none of them.
     */
    public void add(Shares shares) {
        if (shares.people().isEmpty()) {
            return;
        }
        new TreeMap<>(shares.people()).forEach((user, share) -> {
            val stored = jdbc.sql("SELECT statistics::text FROM app_user WHERE id = :id FOR NO KEY UPDATE")
                    .param("id", user)
                    .query(String.class)
                    .single();
            sum(stored, share).ifPresent(sum -> jdbc.sql("UPDATE app_user SET statistics = :statistics::jsonb WHERE id = :id")
                    .param("id", user)
                    .param("statistics", sum)
                    .update());
        });
        val stored = jdbc.sql("SELECT statistics::text FROM site_statistics FOR UPDATE").query(String.class).single();
        sum(stored, shares.site()).ifPresent(sum -> jdbc.sql("UPDATE site_statistics SET statistics = :statistics::jsonb")
                .param("statistics", sum)
                .update());
    }

    /**
     * @return what the frontend's {@code Statistics} type describes: a count of nothing is left out
     */
    public JsonNode ofUser(UUID userId) {
        return JournalCodec.parse(jdbc.sql("SELECT statistics::text FROM app_user WHERE id = :id")
                .param("id", userId)
                .query(String.class)
                .single());
    }

    public JsonNode ofSite() {
        return JournalCodec.parse(jdbc.sql("SELECT statistics::text FROM site_statistics").query(String.class).single());
    }

    // empty where what is stored can't be read, which mustn't keep a game from ending
    private Optional<String> sum(String stored, Statistics added) {
        try {
            val before = (Statistics) codec.values().read(JournalCodec.parse(stored), Statistics.class);
            return Optional.of(JournalCodec.stringify(codec.values().write(before.plus(added), Statistics.class)));
        } catch (CodecException e) {
            log.error("Statistics can't be read, so nothing was added to them: {}", stored, e);
            return Optional.empty();
        }
    }
}
