package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.util.List;
import java.util.UUID;

/**
 * Once: {@code response_time} for the play-by-email games that ended before {@code V59}, which the end of a game fills
 * from then on. In Java, as whom a game asked is only in its journal. A bean, so that Spring hands it to Flyway, on whose
 * connection it runs: the application's own repositories wait for the migrations.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class V60__Response_times_of_ended_games extends BaseJavaMigration {

    // The format every readable journal has at this version: a later one's migration comes after this. The games of
    // before format 53 kept theirs, and no version reads them any more.
    private static final int FORMAT = 76;

    private final JournalCodec codec;

    @Override
    public void migrate(Context context) {
        val connection = new SingleConnectionDataSource(context.getConnection(), true);
        val jdbc = JdbcClient.create(connection);
        val store = new JournalStore(new JdbcTemplate(connection), codec);
        val responseTimes = new ResponseTimes(jdbc);
        val games = jdbc.sql("""
                        SELECT id FROM game_bundle g
                        WHERE mode = 'STANDARD' AND pace = 'PBEM' AND NOT practice AND end_reason = 'WON'
                          AND format_version = :format
                          AND NOT EXISTS (SELECT 1 FROM response_time t WHERE t.game_bundle_id = g.id)""")
                .param("format", FORMAT)
                .query(UUID.class)
                .list();
        int read = 0;
        for (val game : games) {
            final List<Response> responses;
            try {
                val stored = store.load(game);
                responses = Response.of(stored.journal(), stored.times());
            } catch (RuntimeException e) {
                // one bad journal mustn't stop the deploy
                log.warn("The response times of the ended game {} couldn't be read", game, e);
                continue;
            }
            responseTimes.record(game, responses);
            read++;
        }
        log.info("Read the response times of {} of {} ended games", read, games.size());
    }
}
