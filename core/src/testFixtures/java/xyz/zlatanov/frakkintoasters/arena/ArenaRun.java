package xyz.zlatanov.frakkintoasters.arena;

import lombok.SneakyThrows;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.ProcessorRegistry;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.fuzz.Finding;
import xyz.zlatanov.frakkintoasters.fuzz.Playout;
import xyz.zlatanov.frakkintoasters.fuzz.PlayoutResult;
import xyz.zlatanov.frakkintoasters.fuzz.ProductionEvents;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
                     String cylonTuning, String objective) {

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
                    default -> throw new IllegalArgumentException("Unknown argument " + args[i]);
                }
            }
            if (games < 1 || threads < 1 || rounds < 1) {
                throw new IllegalArgumentException("--games, --threads and --rounds take 1 or more");
            }
            if (!List.of("KOBOL", "EARTH", "IONIAN_NEBULA", "ALL").contains(objective.toUpperCase())) {
                throw new IllegalArgumentException("--objective takes KOBOL, EARTH, IONIAN_NEBULA or all: " + objective);
            }
            ArenaPlayer.parse(humans, humanTuning);
            ArenaPlayer.parse(cylons, cylonTuning);
            return new Arguments(games, playerCounts(players), players, firstSeed, seed, threads, rounds, report,
                    traceDir, humans, cylons, humanTuning, cylonTuning, objective);
        }

        ObjectiveCard objective(long seed) {
            return switch (objective.toUpperCase()) {
                case "KOBOL" -> ObjectiveCard.KOBOL;
                case "EARTH" -> ObjectiveCard.EARTH;
                case "IONIAN_NEBULA" -> ObjectiveCard.IONIAN_NEBULA;
                // the three by turns from seed 1, as the fuzzer's "all"
                default -> switch ((int) Math.floorMod(seed, 3L)) {
                    case 1 -> ObjectiveCard.KOBOL;
                    case 2 -> ObjectiveCard.EARTH;
                    default -> ObjectiveCard.IONIAN_NEBULA;
                };
            };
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
        Playout.Options options(long seed) {
            return Playout.Options.defaults()
                    .withRoundCap(rounds)
                    .withObjective(objective(seed))
                    .withProbeChance(0)
                    .withMutationChance(0)
                    .withAnytimeChance(0)
                    .withPassModes(PassModes.RECOMMENDED);
        }
    }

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
            val result = play(players, arguments.seed(), arguments, true);
            val game = result.game();
            if (arguments.traceDir() != null) {
                Files.createDirectories(arguments.traceDir());
                val file = arguments.traceDir().resolve(players + "p-" + arguments.seed() + ".txt");
                Files.write(file, game.trace, StandardCharsets.UTF_8);
                System.out.println("trace: " + file);
            }
            System.out.println(players + " players, seed " + arguments.seed() + ": "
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
                completion.submit(() -> play(players, gameSeed, arguments, false));
                tasks++;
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
                arguments.objective());
        ArenaReport.write(report, run, totals);
        System.out.println("arena: " + tasks + " games in " + ArenaReport.duration(run.duration()) + ", "
                + totals.fallbackCount() + " fallbacks, " + totals.results().findings().size() + " findings: " + report);
    }

    static Result play(int players, long seed, Arguments arguments, boolean traced) {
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
        val options = arguments.options(seed);
        try {
            val playout = Playout.play(players, seed, options, seat -> seats[seat], game::end);
            return new Result(playout, game);
        } catch (Throwable thrown) {
            val finding = Finding.of(Finding.Kind.FUZZER, thrown, "Arena");
            return new Result(new PlayoutResult(players, seed, options.objective(), false, Optional.empty(),
                    Optional.empty(), 0, 0, finding, List.of(finding), List.of(), Set.of(), ""), game);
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
