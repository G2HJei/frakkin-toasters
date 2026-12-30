package xyz.zlatanov.frakkintoasters.arena;

import lombok.SneakyThrows;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.ProcessorRegistry;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.fuzz.Finding;
import xyz.zlatanov.frakkintoasters.fuzz.FuzzRun;
import xyz.zlatanov.frakkintoasters.fuzz.Playout;
import xyz.zlatanov.frakkintoasters.fuzz.PlayoutResult;
import xyz.zlatanov.frakkintoasters.fuzz.ProductionEvents;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.PracticeOptions;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterPool;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

/**
 * The run behind {@code ./gradlew :core:arena}: seeded games with a player per side (a bot preset, {@code default} for
 * the default policy alone, {@code random} for the fuzzer), on the fuzzer's playout loop, then {@code bot-report.md}.
 * With {@code --seed} it plays that seed for each player count and prints each game, leaving the report alone.
 */
public final class ArenaRun {

    record Arguments(int games, List<Integer> players, String playersText, long firstSeed, Long seed, int threads,
                     int rounds, Path report, Path traceDir, String humans, String cylons, String humanTuning,
                     String cylonTuning, String objective, boolean practice, String talk, Path results,
                     Path baseline) {

        static Arguments parse(String... args) {
            var games = 100;
            var players = "3-7";
            var firstSeed = 1L;
            Long seed = null;
            var threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
            // bots that send each other to the "Brig" play slow games: at 50 rounds some are still going
            var rounds = ROUND_CAP;
            var report = Path.of("bot-report.md");
            Path traceDir = null;
            var humans = "steady";
            var cylons = "steady";
            String humanTuning = null;
            String cylonTuning = null;
            var objective = "KOBOL";
            var options = DEFAULT;
            var talk = ArenaTalk.ON;
            Path results = null;
            Path baseline = null;
            for (int i = 0; i < args.length; i += 2) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("No value for " + args[i]);
                }
                val value = args[i + 1].strip();
                switch (args[i]) {
                    case "--games" -> games = Integer.parseInt(value);
                    case "--players" -> players = value;
                    case "--first-seed" -> firstSeed = Long.parseLong(value);
                    case "--seed" -> seed = Long.parseLong(value);
                    case "--threads" -> threads = Integer.parseInt(value);
                    case "--rounds" -> rounds = Integer.parseInt(value);
                    case "--report" -> report = Path.of(value);
                    case "--trace-dir" -> traceDir = Path.of(value);
                    case "--humans" -> humans = value;
                    case "--cylons" -> cylons = value;
                    case "--human-tuning" -> humanTuning = value;
                    case "--cylon-tuning" -> cylonTuning = value;
                    case "--objective" -> objective = value;
                    case "--options" -> options = value;
                    case "--talk" -> talk = value;
                    case "--results" -> results = Path.of(value);
                    case "--baseline" -> baseline = Path.of(value);
                    default -> throw new IllegalArgumentException("Unknown argument " + args[i]);
                }
            }
            if (games < 1 || threads < 1 || rounds < 1) {
                throw new IllegalArgumentException("--games, --threads and --rounds take 1 or more");
            }
            if (!objective.equalsIgnoreCase(EACH) && !FuzzRun.OBJECTIVES.contains(objective.toUpperCase())) {
                throw new IllegalArgumentException("--objective takes KOBOL, EARTH, IONIAN_NEBULA, NEW_CAPRICA, all or "
                        + "each: " + objective);
            }
            if (!options.equals(DEFAULT) && !options.equals(PRACTICE)) {
                throw new IllegalArgumentException("--options takes default or practice: " + options);
            }
            ArenaTalk.kinds(talk);
            ArenaPlayer.parse(humans, humanTuning);
            ArenaPlayer.parse(cylons, cylonTuning);
            return new Arguments(games, playerCounts(players), players, firstSeed, seed, threads, rounds, report,
                    traceDir, humans, cylons, humanTuning, cylonTuning, objective, options.equals(PRACTICE), talk,
                    results, baseline);
        }

        // "all" plays the four by turns, as the fuzzer's, "each" every seed at the four of them
        List<ObjectiveCard> objectives(long seed) {
            return objective.equalsIgnoreCase(EACH) ? List.of(ObjectiveCard.values())
                    : List.of(FuzzRun.objective(objective, seed));
        }

        static List<Integer> playerCounts(String text) {
            val counts = new ArrayList<Integer>();
            for (val part : text.split(",")) {
                val range = part.strip().split("-");
                val from = Integer.parseInt(range[0].strip());
                val to = range.length > 1 ? Integer.parseInt(range[1].strip()) : from;
                IntStream.rangeClosed(from, to).forEach(counts::add);
            }
            if (counts.isEmpty() || counts.stream().anyMatch(count -> count < 3 || count > 7)) {
                throw new IllegalArgumentException("A game has 3 to 7 players: " + text);
            }
            return counts.stream().distinct().sorted().toList();
        }

        // Bots answer only what is listed: no probes, no mutations; a bot reveals its Motive Cards itself. Every seat
        // has the recommended auto-pass toggles, as a bot's seat has at the table.
        Playout.Options options(int players, ObjectiveCard objective) {
            return Playout.Options.defaults()
                    .withRoundCap(rounds)
                    .withObjective(objective)
                    .withGameOptions(gameOptions(players, objective))
                    .withProbeChance(0)
                    .withMutationChance(0)
                    .withAnytimeChance(0)
                    .withPassModes(PassModes.RECOMMENDED);
        }

        // the practice options ban the Cylon Leaders, whom the largest game can't do without
        private GameOptions gameOptions(int players, ObjectiveCard objective) {
            if (!practice) {
                return GameOptions.DEFAULT;
            }
            val options = PracticeOptions.of(objective);
            return CharacterPool.needsCylonLeader(players)
                    ? options.toBuilder().bannedCharacters(List.of()).build() : options;
        }
    }

    // --objective: every seed at each of the four
    static final String EACH     = "each";
    // --options: the lobby's, or those recommended for a practice game (PracticeOptions)
    static final String DEFAULT  = "default";
    static final String PRACTICE = "practice";

    static final int ROUND_CAP = 300;

    // the inputs a single game prints before a finding
    private static final int LAST_INPUTS = 40;

    record Result(PlayoutResult playout, ArenaGame game) {
    }

    private ArenaRun() {
    }

    public static void main(String[] args) {
        val arguments = Arguments.parse(args);
        // ClasspathScanner opens a zip file system per jar, which two threads can't do at once: scan before the pool.
        ProductionEvents.types();
        ProcessorRegistry.hasProcessor(Event.class);
        if (arguments.seed() != null) {
            single(arguments);
        } else {
            batch(arguments);
        }
    }

    @SneakyThrows
    private static void single(Arguments arguments) {
        for (val players : arguments.players()) {
            for (val objective : arguments.objectives(arguments.seed())) {
                single(players, objective, arguments);
            }
        }
    }

    @SneakyThrows
    private static void single(int players, ObjectiveCard objective, Arguments arguments) {
        val result = play(players, arguments.seed(), objective, arguments, true);
        val game = result.game();
        if (arguments.traceDir() != null) {
            Files.createDirectories(arguments.traceDir());
            val file = arguments.traceDir().resolve(players + "p-" + arguments.seed()
                    + (arguments.objective().equalsIgnoreCase(EACH) ? "-" + objective : "") + ".txt");
            Files.write(file, game.trace, StandardCharsets.UTF_8);
            System.out.println("trace: " + file);
        }
        System.out.println(players + " players, " + objective + ", seed " + arguments.seed() + ": "
                + (game.winner == null ? "no winner" : game.winner + " won") + ", turn " + game.turns
                + ", distance " + game.distance + ", " + game.answerTime.total() + " bot answers, "
                + game.fallbacks.size() + " fallbacks\n    " + game.endState);
        for (val finding : result.playout().findings()) {
            System.out.println("  " + finding.id() + " " + finding.kind() + ": " + finding.summary());
            if (finding.pause() != null) {
                System.out.println("    at " + finding.pause().where() + "\n    " + finding.detail().lines()
                        .limit(12).reduce((a, b) -> a + "\n    " + b).orElse("") + "\n    inputs before it:");
                val inputs = finding.pause().inputs();
                inputs.subList(Math.max(0, inputs.size() - LAST_INPUTS), inputs.size())
                        .forEach(input -> System.out.println("      " + input));
            }
        }
        for (val fallback : game.fallbacks) {
            System.out.println("  fallback " + fallback);
        }
    }

    @SneakyThrows
    private static void batch(Arguments arguments) {
        val started = LocalDateTime.now();
        val start = System.nanoTime();
        val pool = Executors.newFixedThreadPool(arguments.threads());
        val completion = new ExecutorCompletionService<Result>(pool);
        var tasks = 0;
        for (val players : arguments.players()) {
            for (long seed = arguments.firstSeed(); seed < arguments.firstSeed() + arguments.games(); seed++) {
                val gameSeed = seed;
                for (val objective : arguments.objectives(seed)) {
                    completion.submit(() -> play(players, gameSeed, objective, arguments, false));
                    tasks++;
                }
            }
        }
        System.out.println("arena: " + tasks + " games, " + arguments.threads() + " threads, humans "
                + arguments.humans() + ", cylons " + arguments.cylons());
        val totals = new ArenaTotals();
        var lastReport = System.nanoTime();
        for (int done = 1; done <= tasks; done++) {
            totals.add(completion.take().get());
            val now = System.nanoTime();
            if (done == tasks || done % Math.max(1, tasks / 10) == 0 || now - lastReport > 30_000_000_000L) {
                lastReport = now;
                System.out.println("arena: " + done + "/" + tasks + " games, " + totals.fallbackCount() + " fallbacks, "
                        + totals.results().failed() + " stopped, " + ArenaReport.duration(Duration.ofNanos(now - start)));
            }
        }
        pool.shutdown();
        val report = arguments.report().toAbsolutePath();
        val run = new ArenaReport.Run(started, Duration.ofNanos(System.nanoTime() - start), commit(report.getParent()),
                arguments.firstSeed(), arguments.games(), arguments.playersText(), arguments.rounds(),
                arguments.humans(), arguments.cylons(), arguments.humanTuning(), arguments.cylonTuning(),
                arguments.objective(), arguments.practice(), arguments.talk());
        val pairs = arguments.baseline() == null ? null
                : ArenaPairs.table(ArenaPairs.read(arguments.baseline()), totals.winners());
        ArenaReport.write(report, run, totals, pairs);
        if (arguments.results() != null) {
            ArenaPairs.write(arguments.results(), totals.winners());
        }
        System.out.println("arena: " + tasks + " games in " + ArenaReport.duration(run.duration()) + ", "
                + totals.fallbackCount() + " fallbacks, " + totals.results().findings().size() + " findings: " + report);
        if (pairs != null) {
            System.out.println(pairs);
        }
    }

    static Result play(int players, long seed, ObjectiveCard objective, Arguments arguments, boolean traced) {
        val game = new ArenaGame(players, seed);
        if (traced) {
            game.trace = new ArrayList<>();
        }
        val humans = ArenaPlayer.parse(arguments.humans(), arguments.humanTuning());
        val cylons = ArenaPlayer.parse(arguments.cylons(), arguments.cylonTuning());
        val seats = new ArenaSeat[players + 1];
        for (int seat = 1; seat <= players; seat++) {
            seats[seat] = new ArenaSeat(seat, seed, game, humans, cylons);
        }
        val options = arguments.options(players, objective);
        val kinds = ArenaTalk.kinds(arguments.talk());
        val talk = kinds.isEmpty() ? null : new ArenaTalk(seats, game, kinds);
        try {
            val playout = Playout.play(players, seed, options, seat -> seats[seat],
                    talk == null ? null : talk::before, engine -> game.end(engine, seats[1].memory(engine)));
            return new Result(playout, game);
        } catch (Throwable thrown) {
            val finding = Finding.of(Finding.Kind.FUZZER, thrown, "Arena");
            return new Result(PlayoutResult.broken(players, seed, options, finding), game);
        }
    }

    private static String commit(Path root) {
        try {
            val process = new ProcessBuilder("git", "rev-parse", "--short", "HEAD").directory(root.toFile())
                    .redirectErrorStream(true).start();
            try (val reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                val line = reader.readLine();
                return process.waitFor() == 0 && line != null ? line.strip() : "unknown";
            }
        } catch (Exception e) {
            return "unknown";
        }
    }
}
