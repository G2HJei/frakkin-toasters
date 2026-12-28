package xyz.zlatanov.frakkintoasters.backend.achievement;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.statistics.GameTable.Finished;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The achievements of each person ({@code app_user.achievements}).
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AchievementStore {

    private final JdbcClient   jdbc;
    private final JournalCodec codec;

    /**
     * An achievement a game earned someone at its table, with the highest of its tiers it came to.
     */
    public record Unlocked(int playerNumber, Achievement achievement, int tier) {
    }

    private record Stored(String achievements, String statistics) {
    }

    /**
     * In the transaction that ends the game, after its statistics are added, which locks the rows. A fault in what it earns
     * someone never keeps the game from ending: he gets nothing for it then.
     *
     * @param finished who held a seat to its end
     */
    public void award(UUID gameBundleId, Map<UUID, Finished> finished, Instant at) {
        new TreeMap<>(finished).forEach((user, game) -> stored(user).flatMap(stored -> {
            try {
                return Optional.of(read(stored.achievements()).with(game, statistics(stored), gameBundleId, at));
            } catch (RuntimeException e) {
                log.error("What game {} earned user {} couldn't be read", gameBundleId, user, e);
                return Optional.empty();
            }
        }).ifPresent(achievements -> save(user, achievements)));
    }

    private void save(UUID userId, Achievements achievements) {
        jdbc.sql("UPDATE app_user SET achievements = :achievements::jsonb WHERE id = :id")
                .param("id", userId)
                .param("achievements", JournalCodec.stringify(codec.values().write(achievements, Achievements.class)))
                .update();
    }

    /**
     * @return one per achievement, those he didn't earn yet too; none where what is stored can't be read
     */
    public List<Standing> of(UUID userId) {
        return stored(userId).map(stored -> {
            try {
                return read(stored.achievements()).standings(statistics(stored));
            } catch (CodecException e) {
                log.error("The achievements of user {} can't be read", userId, e);
                return List.<Standing>of();
            }
        }).orElse(List.of());
    }

    /**
     * What each of these people has: the last tier of each achievement he earned.
     */
    public Map<UUID, Map<Achievement, Integer>> tiers(List<UUID> users) {
        return users.isEmpty() ? Map.of() : tiers(jdbc.sql("SELECT id, achievements::text FROM app_user WHERE id IN (:users)")
                .param("users", users));
    }

    /**
     * The rank of each person in a game: the tier of {@code CHAIN_OF_COMMAND} he came to. Who has none yet is left out.
     */
    public Map<UUID, Integer> ranks(UUID gameBundleId) {
        val ranks = new HashMap<UUID, Integer>();
        tiers(jdbc.sql("""
                        SELECT u.id, u.achievements::text FROM participant p JOIN app_user u ON u.id = p.user_id
                        WHERE p.game_bundle_id = :game AND u.bot IS NULL""")
                .param("game", gameBundleId)).forEach((user, tiers) -> {
            if (tiers.containsKey(Achievement.CHAIN_OF_COMMAND)) {
                ranks.put(user, tiers.get(Achievement.CHAIN_OF_COMMAND));
            }
        });
        return ranks;
    }

    private Map<UUID, Map<Achievement, Integer>> tiers(StatementSpec people) {
        val tiers = new HashMap<UUID, Map<Achievement, Integer>>();
        people.query(row -> {
            val user = row.getObject("id", UUID.class);
            try {
                tiers.put(user, read(row.getString("achievements")).tiers());
            } catch (CodecException e) {
                log.error("The achievements of user {} can't be read", user, e);
            }
        });
        return tiers;
    }

    /**
     * What a finished game earned those who held its seats to the end, by seat and in the order of the achievements.
     */
    public List<Unlocked> ofGame(UUID gameBundleId) {
        return jdbc.sql("""
                        SELECT h.player_number, u.achievements::text FROM seat_holder h JOIN app_user u ON u.id = h.user_id
                        WHERE h.game_bundle_id = :game AND h.until IS NULL
                        ORDER BY h.player_number""")
                .param("game", gameBundleId)
                .query((row, ignored) -> Map.entry(row.getInt("player_number"), row.getString("achievements")))
                .list().stream()
                .flatMap(seat -> unlocked(gameBundleId, seat.getKey(), seat.getValue()).stream())
                .toList();
    }

    private List<Unlocked> unlocked(UUID gameBundleId, int seat, String achievements) {
        val tiers = new TreeMap<Achievement, Integer>();
        try {
            read(achievements).awards().stream()
                    .filter(award -> award.gameId().equals(gameBundleId))
                    .forEach(award -> tiers.merge(award.achievement(), award.tier(), Math::max));
        } catch (CodecException e) {
            log.error("The achievements of seat {} of game {} can't be read", seat, gameBundleId, e);
        }
        return tiers.entrySet().stream().map(tier -> new Unlocked(seat, tier.getKey(), tier.getValue())).toList();
    }

    private Optional<Stored> stored(UUID userId) {
        return jdbc.sql("SELECT achievements::text, statistics::text FROM app_user WHERE id = :id")
                .param("id", userId)
                .query((row, ignored) -> new Stored(row.getString("achievements"), row.getString("statistics")))
                .optional();
    }

    private Achievements read(String json) {
        return (Achievements) codec.values().read(JournalCodec.parse(json), Achievements.class);
    }

    private Statistics statistics(Stored stored) {
        return (Statistics) codec.values().read(JournalCodec.parse(stored.statistics()), Statistics.class);
    }
}
