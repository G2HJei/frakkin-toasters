package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.game.JournalStore;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.statistics.GameTable.Shares;
import xyz.zlatanov.frakkintoasters.projection.GameTally;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Once: the statistics {@code V73} made room for, of the games that ended before it and the sandboxes still there, which
 * the end of a game and a new sandbox add to from then on. In Java, as what a player did is only in the journal. A bean,
 * so that Spring hands it to Flyway, on whose connection it runs: the application's own repositories wait for the
 * migrations.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class V74__Statistics_of_ended_games extends BaseJavaMigration {

    // The format every readable journal has at this version, as V60 has its own.
    private static final int FORMAT = 87;

    private final JournalCodec codec;

    private record Ended(UUID id, boolean won) {
    }

    @Override
    public void migrate(Context context) {
        val connection = new SingleConnectionDataSource(context.getConnection(), true);
        val jdbc = JdbcClient.create(connection);
        val journals = new JournalStore(new JdbcTemplate(connection), codec);
        val statistics = new StatisticsStore(jdbc, codec);
        // an abandoned game, which V75 deletes, counts for who left it; a won one of an older format can't be read, so it
        // counts nothing
        val games = jdbc.sql("""
                        SELECT id, end_reason = 'WON' AS won FROM game_bundle
                        WHERE mode = 'STANDARD' AND status = 'FINISHED'
                          AND (end_reason = 'ABANDONED' OR end_reason = 'WON' AND format_version = :format)""")
                .param("format", FORMAT)
                .query((row, ignored) -> new Ended(row.getObject("id", UUID.class), row.getBoolean("won")))
                .list();
        val people = new HashMap<UUID, Statistics>();
        var site = Statistics.NONE;
        int read = 0;
        for (val game : games) {
            final Optional<Shares> shares;
            try {
                val table = GameTable.of(jdbc, game.id()).orElseThrow();
                shares = game.won() ? won(journals.load(game.id()), table) : Optional.of(table.unfinished());
            } catch (RuntimeException e) {
                // one bad journal mustn't stop the deploy
                log.warn("The statistics of the ended game {} couldn't be read", game.id(), e);
                continue;
            }
            if (shares.isPresent()) {
                shares.get().people().forEach((user, share) -> people.merge(user, share, Statistics::plus));
                site = site.plus(shares.get().site());
                read++;
            }
        }
        statistics.add(new Shares(people, site));
        jdbc.sql("SELECT host_user_id, objective FROM game_bundle WHERE mode = 'SANDBOX'")
                .query((row, ignored) -> Map.entry(row.getObject("host_user_id", UUID.class),
                        ObjectiveCard.valueOf(row.getString("objective"))))
                .list()
                .forEach(sandbox -> statistics.sandboxCreated(sandbox.getKey(), sandbox.getValue()));
        log.info("Read the statistics of {} of {} ended games", read, games.size());
    }

    private static Optional<Shares> won(JournalStore.Stored stored, GameTable table) {
        return GameTally.of(stored.journal().entries(), table.holders(stored.times())).map(table::won);
    }
}
