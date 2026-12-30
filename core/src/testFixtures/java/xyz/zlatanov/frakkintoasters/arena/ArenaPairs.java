package xyz.zlatanov.frakkintoasters.arena;

import lombok.SneakyThrows;
import lombok.val;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Who won each game of a run, kept in a file ({@code --results}) and set against those of an earlier run
 * ({@code --baseline}): the same players, objective and seed make a pair. A pair shares its setup and its decks, so its
 * difference says more than two win rates of different games would.
 */
final class ArenaPairs {

    /**
     * One game of a run.
     */
    record Key(int players, ObjectiveCard objective, long seed) implements Comparable<Key> {

        private static final Comparator<Key> ORDER = Comparator.comparingInt(Key::players)
                .thenComparing(Key::objective).thenComparingLong(Key::seed);

        @Override
        public int compareTo(Key other) {
            return ORDER.compare(this, other);
        }
    }

    private static final String NOBODY = "nobody";

    private ArenaPairs() {
    }

    @SneakyThrows
    static void write(Path file, Map<Key, Team> winners) {
        Files.write(file, new TreeMap<>(winners).entrySet().stream()
                .map(game -> game.getKey().players() + " " + game.getKey().objective() + " " + game.getKey().seed() + " "
                        + (game.getValue() == null ? NOBODY : game.getValue()))
                .toList(), StandardCharsets.UTF_8);
    }

    @SneakyThrows
    static Map<Key, Team> read(Path file) {
        val winners = new TreeMap<Key, Team>();
        for (val line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            val parts = line.split(" ");
            winners.put(new Key(Integer.parseInt(parts[0]), ObjectiveCard.valueOf(parts[1]), Long.parseLong(parts[2])),
                    parts[3].equals(NOBODY) ? null : Team.valueOf(parts[3]));
        }
        return winners;
    }

    /**
     * How much more often the humans won than in the same games of the baseline, in points, with the standard error of
     * the pairs' differences.
     */
    static String table(Map<Key, Team> baseline, Map<Key, Team> winners) {
        val pairs = winners.keySet().stream().filter(baseline::containsKey).sorted().toList();
        val out = new StringBuilder("| Games | Pairs | Baseline | Humans won | Change |\n|---|---|---|---|---|\n");
        out.append(row("All", baseline, winners, pairs, key -> true));
        pairs.stream().map(Key::objective).distinct().sorted().forEach(objective ->
                out.append(row(objective.name(), baseline, winners, pairs, key -> key.objective() == objective)));
        pairs.stream().map(Key::players).distinct().sorted().forEach(players ->
                out.append(row(players + " players", baseline, winners, pairs, key -> key.players() == players)));
        return out.toString();
    }

    private static String row(String label, Map<Key, Team> baseline, Map<Key, Team> winners, List<Key> pairs,
                              Predicate<Key> of) {
        val games = pairs.stream().filter(of).toList();
        val before = won(baseline, games);
        val after = won(winners, games);
        val mean = (double) (after - before) / games.size();
        val changed = games.stream().filter(key -> (winners.get(key) == Team.HUMANS) != (baseline.get(key) == Team.HUMANS))
                .count();
        // a pair differs by 1, 0 or -1, so its square is whether it differs at all
        val error = Math.sqrt(((double) changed / games.size() - mean * mean) / games.size());
        return String.format(Locale.ROOT, "| %s | %d | %.1f%% | %.1f%% | %+.1f ± %.1f |%n", label, games.size(),
                100.0 * before / games.size(), 100.0 * after / games.size(), 100 * mean, 100 * error)
                .replace(System.lineSeparator(), "\n");
    }

    private static long won(Map<Key, Team> winners, Collection<Key> games) {
        return games.stream().filter(key -> winners.get(key) == Team.HUMANS).count();
    }
}
