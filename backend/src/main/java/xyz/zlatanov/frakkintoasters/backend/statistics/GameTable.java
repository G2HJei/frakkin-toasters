package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.val;
import org.springframework.jdbc.core.simple.JdbcClient;
import xyz.zlatanov.frakkintoasters.backend.game.SeatHoldings;
import xyz.zlatanov.frakkintoasters.backend.game.SeatHoldings.Holding;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.GamesPlayed;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.ObjectiveStatistics;
import xyz.zlatanov.frakkintoasters.projection.Feat;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.projection.GameReport.MomentKind;
import xyz.zlatanov.frakkintoasters.projection.GameTally;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SeatFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.SeatHolders;
import xyz.zlatanov.frakkintoasters.projection.Totals;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

/**
 * The people of a standard game that began, and what its end adds to the statistics of each. A bot has none.
 */
public record GameTable(ObjectiveCard objective, boolean practice, boolean live, SeatHoldings holdings) {

    /**
     * @param people what the game adds for each person
     * @param site   what it adds for the site
     */
    public record Shares(Map<UUID, Statistics> people, Statistics site) {
    }

    /**
     * What a person who held a seat to the game's end did in it, and what became of it.
     */
    public record Finished(GamesPlayed games, Set<Feat> feats, GameReport report) {

        public PlayerStatistics play() {
            return games.play();
        }

        public boolean won() {
            return !games.results().won().isEmpty();
        }

        public boolean won(Side side) {
            return games.results().won().containsKey(side);
        }

        public boolean wonUnrevealed() {
            return games.results().wonUnrevealed() > 0;
        }

        public boolean endedBy(Ending ending) {
            return games.table().humansLostBy().containsKey(ending);
        }

        public boolean told(MomentKind kind) {
            return report.story().stream().anyMatch(moment -> moment.kind() == kind);
        }

        public int left(Resource resource) {
            val end = report.resources().getLast();
            return switch (resource) {
                case FUEL -> end.fuel();
                case FOOD -> end.food();
                case MORALE -> end.morale();
                case POPULATION -> end.population();
            };
        }
    }

    /**
     * @return empty for a sandbox
     */
    public static Optional<GameTable> of(JdbcClient jdbc, UUID gameBundleId) {
        return jdbc.sql("SELECT objective, practice, pace FROM game_bundle WHERE id = :id AND mode = 'STANDARD'")
                .param("id", gameBundleId)
                .query((row, ignored) -> new GameTable(ObjectiveCard.valueOf(row.getString("objective")),
                        row.getBoolean("practice"), row.getString("pace").equals("LIVE"), SeatHoldings.of(jdbc, gameBundleId)))
                .optional();
    }

    /**
     * What happens at a seat while nobody holds it is nobody's.
     *
     * @param times when each entry of the journal was stored, null where it isn't known
     */
    public SeatHolders holders(List<Instant> times) {
        val people = people();
        return (seat, entry) -> Optional.ofNullable(times.get(entry))
                .flatMap(time -> holdings.at(seat, time))
                .filter(holding -> !holding.bot())
                .map(holding -> (long) people.indexOf(holding.userId()))
                .orElse(null);
    }

    /**
     * @param tally read with {@link #holders}
     */
    public Shares won(GameTally tally) {
        val people = people();
        val shares = new LinkedHashMap<UUID, Statistics>();
        var all = GamesPlayed.NONE;
        for (val user : people) {
            val games = games(user, tally);
            all = Totals.sum(all, games);
            shares.put(user, statistics(seatAtTheEnd(user).isPresent() ? Totals.sum(games, table(tally)) : games));
        }
        val site = GamesPlayed.builder().site(tally.site()).build();
        return new Shares(shares, statistics(Totals.sum(Totals.sum(all, table(tally)), site)));
    }

    /**
     * Who left the game before its end isn't here.
     *
     * @param tally read with {@link #holders}
     */
    public Map<UUID, Finished> finished(GameTally tally) {
        return people().stream().filter(user -> seatAtTheEnd(user).isPresent()).collect(toMap(identity(),
                user -> new Finished(Totals.sum(games(user, tally), table(tally)),
                        tally.feats().getOrDefault(idOf(user), Set.of()), tally.report())));
    }

    /**
     * Of a game that is abandoned or deleted before it was won: only who left it before counts, and nothing he did in it.
     */
    public Shares unfinished() {
        val left = people().stream().filter(user -> seatAtTheEnd(user).isEmpty()).toList();
        return new Shares(left.stream().collect(toMap(identity(), ignored -> left(1))), left(left.size()));
    }

    private GamesPlayed games(UUID user, GameTally tally) {
        val seat = seatAtTheEnd(user);
        return GamesPlayed.builder()
                .left(seat.isPresent() ? 0 : 1)
                .seatsFilled(seatsFilled(user))
                .results(seat.map(held -> tally.seats().get(held)).orElse(SeatFigures.NONE))
                .play(tally.play().getOrDefault(idOf(user), PlayerStatistics.NONE))
                .playedIn(1)
                .build();
    }

    private Statistics left(int people) {
        return statistics(GamesPlayed.builder().left(people).build());
    }

    private GamesPlayed table(GameTally tally) {
        val bots = holdings.all().stream().filter(holding -> holding.bot() && holding.until() == null).count();
        return GamesPlayed.builder().live(live ? 1 : 0).bots((int) bots).table(tally.game()).build();
    }

    private Statistics statistics(GamesPlayed games) {
        return Statistics.of(objective, practice ? new ObjectiveStatistics(0, null, games) : new ObjectiveStatistics(0, games, null));
    }

    // the tally knows them by it
    private long idOf(UUID user) {
        return people().indexOf(user);
    }

    // always in the same order
    private List<UUID> people() {
        return holdings.all().stream().filter(holding -> !holding.bot()).map(Holding::userId).distinct().sorted().toList();
    }

    private Optional<Integer> seatAtTheEnd(UUID user) {
        return holdings.all().stream()
                .filter(holding -> holding.userId().equals(user) && holding.until() == null)
                .map(Holding::seat)
                .findFirst();
    }

    // Someone else held it before: who comes back to the seat he left fills none.
    private int seatsFilled(UUID user) {
        return (int) holdings.all().stream()
                .filter(holding -> holding.userId().equals(user))
                .map(Holding::seat)
                .distinct()
                .filter(seat -> !holdings.all().stream().filter(holding -> holding.seat() == seat).findFirst().orElseThrow()
                        .userId().equals(user))
                .count();
    }
}
