package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.fuzz.RunResults;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

import java.util.ArrayList;
import java.util.Arrays;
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

    /**
     * The skill checks of a range of stakes.
     */
    record Checks(int checks, int passed, int partial, long cards, int flipped) {

        Checks plus(ArenaGame.Check check) {
            return new Checks(checks + 1, passed + (check.result() == SkillCheckResult.PASS ? 1 : 0),
                    partial + (check.result() == SkillCheckResult.PARTIAL_PASS ? 1 : 0), cards + check.cards(),
                    flipped + (check.flipped() ? 1 : 0));
        }
    }

    // the lower end of each range of stakes, in resources
    static final double[] STAKES = {0, 1, 3, 10};

    private final Checks[]   checks    = new Checks[STAKES.length];
    private final double[][] suspicion = new double[ArenaGame.BUCKETS][4];

    {
        Arrays.fill(checks, new Checks(0, 0, 0, 0, 0));
    }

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
        for (val check : game.checks) {
            int range = 0;
            while (range + 1 < STAKES.length && check.stakes() >= STAKES[range + 1]) {
                range++;
            }
            checks[range] = checks[range].plus(check);
        }
        for (int bucket = 0; bucket < ArenaGame.BUCKETS; bucket++) {
            for (int i = 0; i < 4; i++) {
                suspicion[bucket][i] += game.suspicion[bucket][i];
            }
        }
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

    synchronized List<Checks> checks() {
        return List.of(checks);
    }

    // by the round bucket: the hidden Cylons' suspicion added up and how many readings, then the humans'
    synchronized double[][] suspicion() {
        return Arrays.stream(suspicion).map(double[]::clone).toArray(double[][]::new);
    }

    synchronized List<String> stops() {
        return stops.stream().sorted().toList();
    }
}
