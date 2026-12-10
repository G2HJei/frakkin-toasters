package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.fuzz.RunResults;
import xyz.zlatanov.frakkintoasters.state.Team;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The games of a run as they come in from the threads, kept as sums.
 */
final class ArenaTotals {

    record Count(int games, int humans, int cylons, int unfinished, int brigStalls, long turns, long distance) {

        Count plus(ArenaGame game) {
            return new Count(games + 1,
                    humans + (game.winner == Team.HUMANS ? 1 : 0),
                    cylons + (game.winner == Team.CYLONS ? 1 : 0),
                    unfinished + (game.winner == null ? 1 : 0),
                    brigStalls + (game.brigStall ? 1 : 0),
                    turns + game.turns / game.players,
                    distance + game.distance);
        }
    }

    // examples of each fallback, by its kind
    private static final int EXAMPLES = 3;

    private final RunResults                         results    = new RunResults();
    private final Map<Integer, Count>                byPlayers  = new TreeMap<>();
    private final Map<String, Map<String, Integer>>  decisions  = new TreeMap<>();
    private final Map<String, List<ArenaGame.Fallback>> fallbacks = new TreeMap<>();
    private final Map<String, Integer>               fallbackCounts = new TreeMap<>();
    private final Histogram                          answerTime = new Histogram();
    private final Histogram                          foldTime   = new Histogram();
    private       int                                fallbackCount;
    // stops that aren't the valid "Brig" stall
    private final List<String>                       stops      = new ArrayList<>();

    synchronized void add(ArenaRun.Result result) {
        results.add(result.playout());
        val game = result.game();
        byPlayers.merge(game.players, new Count(0, 0, 0, 0, 0, 0, 0).plus(game),
                (kept, ignored) -> kept.plus(game));
        game.decisions.forEach((kind, byPolicy) -> byPolicy.forEach((policy, count) ->
                decisions.computeIfAbsent(kind, ignored -> new TreeMap<>()).merge(policy, count, Integer::sum)));
        for (val fallback : game.fallbacks) {
            val key = fallback.what() + " " + fallback.policy() + " " + fallback.kind();
            fallbackCounts.merge(key, 1, Integer::sum);
            val examples = fallbacks.computeIfAbsent(key, ignored -> new ArrayList<>());
            if (examples.size() < EXAMPLES) {
                examples.add(fallback);
            }
            fallbackCount++;
        }
        answerTime.addAll(game.answerTime);
        foldTime.addAll(game.foldTime);
        val stop = result.playout().stoppedBy();
        if (stop != null && !game.brigStall) {
            stops.add(game.players + "p seed " + game.seed + ": " + stop.kind() + " " + stop.summary()
                    + (stop.pause() == null ? "" : " (" + stop.pause().where() + ")"));
        }
    }

    synchronized RunResults results() {
        return results;
    }

    synchronized int fallbackCount() {
        return fallbackCount;
    }

    synchronized Map<Integer, Count> byPlayers() {
        return Map.copyOf(byPlayers);
    }

    synchronized Map<String, Map<String, Integer>> decisions() {
        return decisions;
    }

    synchronized Map<String, List<ArenaGame.Fallback>> fallbacks() {
        return fallbacks;
    }

    synchronized Map<String, Integer> fallbackCounts() {
        return fallbackCounts;
    }

    synchronized Histogram answerTime() {
        return answerTime;
    }

    synchronized Histogram foldTime() {
        return foldTime;
    }

    synchronized List<String> stops() {
        return stops.stream().sorted().toList();
    }
}
