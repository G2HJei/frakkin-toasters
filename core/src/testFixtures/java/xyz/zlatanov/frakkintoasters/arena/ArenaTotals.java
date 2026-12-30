package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.fuzz.Endings;
import xyz.zlatanov.frakkintoasters.fuzz.RunResults;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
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
    private final Map<ObjectiveCard, Count>          byObjective = new EnumMap<>(ObjectiveCard.class);
    // who won each game, null for nobody
    private final Map<ArenaPairs.Key, Team>          winners    = new TreeMap<>();
    // the resources lost by their cause (ArenaGame.losses), over all the games
    private final Map<String, Long>                  losses     = new TreeMap<>();
    private       int                                games;
    // the losses that emptied a resource (ArenaGame.emptied), by how often
    private final Map<String, Integer>               emptied    = new TreeMap<>();
    // what the bots did with their actions (ArenaGame.actions), over all the games
    private final Map<String, Long>                  actions    = new TreeMap<>();
    // the lines the bots said (ArenaGame.lines), over all the games
    private final Map<String, Long>                  lines      = new TreeMap<>();
    // and what came of them (ArenaGame.words)
    private final Map<String, Long>                  words      = new TreeMap<>();
    // how often each event ran, over all the games
    private final Map<String, Long>                  events     = new TreeMap<>();
    // by the ending, the games of each player count
    private final Map<Endings.Ending, Map<Integer, Integer>> endings = new EnumMap<>(Endings.Ending.class);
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
    record Checks(int checks, int passed, int partial, long cards, long humanCards, long needless, int flipped) {

        static final Checks NONE = new Checks(0, 0, 0, 0, 0, 0, 0);

        Checks plus(ArenaGame.Check check) {
            return new Checks(checks + 1, passed + (check.result() == SkillCheckResult.PASS ? 1 : 0),
                    partial + (check.result() == SkillCheckResult.PARTIAL_PASS ? 1 : 0), cards + check.cards(),
                    humanCards + check.humanCards(), needless + check.needless(), flipped + (check.flipped() ? 1 : 0));
        }

        Checks plus(Checks other) {
            return new Checks(checks + other.checks, passed + other.passed, partial + other.partial, cards + other.cards,
                    humanCards + other.humanCards, needless + other.needless, flipped + other.flipped);
        }
    }

    // the stakes of the checks passed and of all of them, added up
    private double stakesPassed;
    private double stakes;

    // the lower end of each range of stakes, in resources
    static final double[] STAKES = {0, 1, 3, 10};

    private final Checks[]   checks    = new Checks[STAKES.length];
    private final double[][] suspicion = new double[ArenaGame.BUCKETS][4];

    /**
     * The reveals of a reason or a power.
     */
    record Reveals(int reveals, long rounds, long distance, int won) {

        static final Reveals NONE = new Reveals(0, 0, 0, 0);

        Reveals plus(ArenaGame.Reveal reveal) {
            return new Reveals(reveals + 1, rounds + reveal.round(), distance + reveal.distance(),
                    won + (reveal.won() ? 1 : 0));
        }
    }

    /**
     * The hidden Cylons: how many revealed, at their execution, and went to the "Brig" while hidden, then revealed.
     */
    record Cylons(int hidden, int revealed, int executed, int brigged, int briggedRevealed) {

        Cylons plus(ArenaGame.HiddenCylon cylon) {
            return new Cylons(hidden + 1, revealed + (cylon.revealed() ? 1 : 0), executed + (cylon.executed() ? 1 : 0),
                    brigged + (cylon.brigged() ? 1 : 0), briggedRevealed + (cylon.brigged() && cylon.revealed() ? 1 : 0));
        }
    }

    private final Map<String, Reveals>      revealsByReason = new TreeMap<>();
    private final Map<LoyaltyCard, Reveals> revealsByPower  = new EnumMap<>(LoyaltyCard.class);
    private       Cylons                    cylons          = new Cylons(0, 0, 0, 0, 0);

    {
        Arrays.fill(checks, Checks.NONE);
    }

    synchronized void add(ArenaRun.Result result) {
        results.add(result.playout());
        val game = result.game();
        byPlayers.merge(game.players, new Count(0, 0, 0, 0, 0, 0, 0).plus(game),
                (kept, ignored) -> kept.plus(game));
        byObjective.merge(result.playout().objective(), new Count(0, 0, 0, 0, 0, 0, 0).plus(game),
                (kept, ignored) -> kept.plus(game));
        winners.put(new ArenaPairs.Key(game.players, result.playout().objective(), game.seed), game.winner);
        game.losses.forEach((cause, amount) -> losses.merge(cause, (long) amount, Long::sum));
        game.emptied.forEach(cause -> emptied.merge(cause, 1, Integer::sum));
        game.events.forEach((event, count) -> events.merge(event, (long) count, Long::sum));
        game.actions.forEach((action, count) -> actions.merge(action, (long) count, Long::sum));
        game.lines.forEach((line, count) -> lines.merge(line, (long) count, Long::sum));
        game.words.forEach((word, count) -> words.merge(word, (long) count, Long::sum));
        games++;
        result.playout().ending().ifPresent(ending -> endings.computeIfAbsent(ending, ignored -> new TreeMap<>())
                .merge(game.players, 1, Integer::sum));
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
            if (check.stakes() > 0) {
                stakes += check.stakes();
                stakesPassed += check.result() == SkillCheckResult.PASS ? check.stakes() : 0;
            }
        }
        for (int bucket = 0; bucket < ArenaGame.BUCKETS; bucket++) {
            for (int i = 0; i < 4; i++) {
                suspicion[bucket][i] += game.suspicion[bucket][i];
            }
        }
        for (val reveal : game.reveals) {
            revealsByReason.merge(reveal.reason(), Reveals.NONE.plus(reveal), (kept, ignored) -> kept.plus(reveal));
            revealsByPower.merge(reveal.card(), Reveals.NONE.plus(reveal), (kept, ignored) -> kept.plus(reveal));
        }
        for (val cylon : game.hiddenCylons) {
            cylons = cylons.plus(cylon);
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

    synchronized Map<ObjectiveCard, Count> byObjective() {
        return new EnumMap<>(byObjective);
    }

    synchronized Map<ArenaPairs.Key, Team> winners() {
        return new TreeMap<>(winners);
    }

    synchronized Map<String, Long> losses() {
        return Map.copyOf(losses);
    }

    synchronized Map<String, Long> actions() {
        return Map.copyOf(actions);
    }

    synchronized Map<String, Long> lines() {
        return Map.copyOf(lines);
    }

    synchronized Map<String, Long> words() {
        return Map.copyOf(words);
    }

    // the share of the stakes the humans won, over the checks they wanted passed
    synchronized double stakesWon() {
        return stakes == 0 ? 0 : stakesPassed / stakes;
    }

    synchronized Map<String, Long> events() {
        return Map.copyOf(events);
    }

    synchronized Map<String, Integer> emptied() {
        return Map.copyOf(emptied);
    }

    synchronized int games() {
        return games;
    }

    synchronized Map<Endings.Ending, Map<Integer, Integer>> endings() {
        return new EnumMap<>(endings);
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

    synchronized Map<String, Reveals> revealsByReason() {
        return Map.copyOf(revealsByReason);
    }

    synchronized Map<LoyaltyCard, Reveals> revealsByPower() {
        return new EnumMap<>(revealsByPower);
    }

    synchronized Cylons cylons() {
        return cylons;
    }

    synchronized List<String> stops() {
        return stops.stream().sorted().toList();
    }
}
