package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.SneakyThrows;
import lombok.val;
import xyz.zlatanov.frakkintoasters.arena.ArenaSeat;
import xyz.zlatanov.frakkintoasters.engine.ProcessorRegistry;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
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
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The run behind {@code ./gradlew :core:fuzz}: seeded games on a thread pool, then the report and a trace per finding.
 * At every pause a game tries every answer on a copy of it, then a bot answers, so the game goes on as a real one would.
 * {@code --fillings} caps the ways of a pick tried at a pause (cards of a hand, ships), {@code all} tries each.
 * With {@code --seed} it plays that seed for each player count, keeps every input in the trace, and leaves the report
 * alone. With {@code --digests} it also writes each game's journal digest to {@code digests.txt} beside the traces, so
 * a change that must leave the games alone can be compared with a run from before it. Such a run plays random legal
 * answers and tries none, without probes and mutations: a bot plays otherwise with every change to it, and the
 * candidates of a probe come from every event class and constant, so a new one would move the run's random draws
 * although no game changed. {@code --objective} takes {@code KOBOL} (the default),
 * {@code EARTH}, {@code IONIAN_NEBULA}, {@code NEW_CAPRICA} or {@code all}, which plays the four by turns (Kobol, Earth,
 * the Ionian Nebula, New Caprica from seed 1). {@code --options} takes {@code mixed} (the default), which draws each
 * game's options from its seed ({@link MixedOptions}), or {@code default}, the lobby's. With {@code --auto-pass}
 * every seat gets random auto-pass toggles, which change now and then, so the engine passes for the players.
 */
public final class FuzzRun {

    /** What {@code --objective} takes, upper case: an objective, or {@code ALL} for the four by turns. */
    public static final List<String> OBJECTIVES = List.of("KOBOL", "EARTH", "IONIAN_NEBULA", "NEW_CAPRICA", "ALL");

    /**
     * The objective a seed plays under {@code --objective}: the one named, or for {@code all} the four by turns
     * (Kobol, Earth, the Ionian Nebula, New Caprica from seed 1), so the same seed always plays the same objective.
     */
    public static ObjectiveCard objective(String objective, long seed) {
        if (!objective.equalsIgnoreCase("ALL")) {
            return ObjectiveCard.valueOf(objective.toUpperCase());
        }
        return switch ((int) Math.floorMod(seed, 4L)) {
            case 1 -> ObjectiveCard.KOBOL;
            case 2 -> ObjectiveCard.EARTH;
            case 3 -> ObjectiveCard.IONIAN_NEBULA;
            default -> ObjectiveCard.NEW_CAPRICA;
        };
    }

    record Arguments(int games, List<Integer> players, String playersText, long firstSeed, Long seed, int threads,
                     int rounds, Path report, Path traces, boolean digests, String objective, boolean mixedOptions,
                     boolean autoPass, int fillings) {

        static Arguments parse(String... args) {
            var games = 100;
            var players = "3-7";
            var firstSeed = 1L;
            Long seed = null;
            var threads = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
            var rounds = Playout.Options.ROUND_CAP;
            var report = Path.of("fuzzer-report.md");
            var traces = Path.of("core/build/fuzz");
            var digests = false;
            var objective = "KOBOL";
            var mixedOptions = true;
            var autoPass = false;
            var fillings = Playout.Options.FILLINGS;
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
                    case "--traces" -> traces = Path.of(value);
                    case "--digests" -> digests = !value.equals("false");
                    case "--objective" -> objective = value;
                    case "--options" -> mixedOptions = switch (value.toLowerCase()) {
                        case "mixed" -> true;
                        case "default" -> false;
                        default -> throw new IllegalArgumentException("--options takes mixed or default: " + value);
                    };
                    case "--auto-pass" -> autoPass = !value.equals("false");
                    case "--fillings" -> fillings = value.equalsIgnoreCase("all") ? Integer.MAX_VALUE
                            : Integer.parseInt(value);
                    default -> throw new IllegalArgumentException("Unknown argument " + args[i]);
                }
            }
            if (games < 1 || threads < 1 || rounds < 1 || fillings < 1) {
                throw new IllegalArgumentException("--games, --threads, --rounds and --fillings take 1 or more");
            }
            if (!OBJECTIVES.contains(objective.toUpperCase())) {
                throw new IllegalArgumentException("--objective takes KOBOL, EARTH, IONIAN_NEBULA, NEW_CAPRICA or all: "
                        + objective);
            }
            return new Arguments(games, playerCounts(players), players, firstSeed, seed, threads, rounds, report,
                    traces, digests, objective, mixedOptions, autoPass, fillings);
        }

        ObjectiveCard objective(long seed) {
            return FuzzRun.objective(objective, seed);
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

        Playout.Options options(int players, long seed) {
            val options = digests ? Playout.Options.defaults().withProbeChance(0).withMutationChance(0)
                    : Playout.Options.smart().withFillings(fillings);
            return options.withRoundCap(rounds).withObjective(objective(seed)).withAutoPass(autoPass)
                    .withGameOptions(mixedOptions ? MixedOptions.of(players, seed) : GameOptions.DEFAULT);
        }
    }

    private FuzzRun() {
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
        Files.createDirectories(arguments.traces());
        for (val players : arguments.players()) {
            val game = play(players, arguments.seed(), arguments.options(players, arguments.seed()).withFullTrace(true));
            val gameTrace = arguments.traces()
                    .resolve(players + "p-" + arguments.seed() + FuzzReport.suffix(game.objective()) + ".txt");
            write(gameTrace, Traces.ofGame(game, arguments.rounds()));
            System.out.println(players + " players, seed " + arguments.seed() + ": " + Traces.outcome(game) + ", "
                    + game.rounds() + " rounds, " + game.inputCount() + " inputs, " + game.tried()
                    + " answers tried, digest " + game.digest() + ". Trace: " + gameTrace);
            for (val finding : game.findings()) {
                val trace = arguments.traces().resolve(FuzzReport.traceName(finding, game));
                write(trace, Traces.ofFinding(game, finding, arguments.rounds()));
                System.out.println("  " + finding.id() + " " + finding.kind() + ": " + finding.summary() + " ("
                        + Optional.ofNullable(finding.pause()).map(Finding.Pause::where).orElse("") + "). Trace: "
                        + trace);
            }
        }
    }

    @SneakyThrows
    private static void batch(Arguments arguments) {
        cleanTraces(arguments.traces());
        val started = LocalDateTime.now();
        val start = System.nanoTime();
        val pool = Executors.newFixedThreadPool(arguments.threads());
        val completion = new ExecutorCompletionService<PlayoutResult>(pool);
        var tasks = 0;
        for (val players : arguments.players()) {
            for (long seed = arguments.firstSeed(); seed < arguments.firstSeed() + arguments.games(); seed++) {
                val gameSeed = seed;
                completion.submit(() -> play(players, gameSeed, arguments.options(players, gameSeed)));
                tasks++;
            }
        }
        System.out.println("fuzz: " + tasks + " games, " + arguments.threads() + " threads");
        val results = new RunResults();
        var lastReport = System.nanoTime();
        for (int done = 1; done <= tasks; done++) {
            results.add(completion.take().get());
            val now = System.nanoTime();
            if (done == tasks || done % Math.max(1, tasks / 10) == 0 || now - lastReport > 30_000_000_000L) {
                lastReport = now;
                System.out.println("fuzz: " + done + "/" + tasks + " games, " + results.failed() + " failed, "
                        + FuzzReport.duration(Duration.ofNanos(now - start)));
            }
        }
        pool.shutdown();
        val report = arguments.report().toAbsolutePath();
        val root = report.getParent();
        val run = new FuzzReport.Run(started, Duration.ofNanos(System.nanoTime() - start), commit(root),
                changedFiles(root), arguments.firstSeed(), arguments.games(), arguments.playersText(),
                arguments.rounds(), root.relativize(arguments.traces().toAbsolutePath()).toString().replace('\\', '/'),
                arguments.objective());
        FuzzReport.write(report, run, results);
        Files.createDirectories(arguments.traces());
        for (val finding : results.findings()) {
            val game = results.example(finding.id());
            write(arguments.traces().resolve(FuzzReport.traceName(finding, game)),
                    Traces.ofFinding(game, finding, arguments.rounds()));
        }
        if (arguments.digests()) {
            val lines = results.games().stream()
                    .map(game -> game.players() + "p " + game.seed()
                            + (game.objective() == ObjectiveCard.KOBOL ? "" : " " + game.objective()) + " " + game.digest())
                    .toList();
            write(arguments.traces().resolve("digests.txt"), String.join("\n", lines) + "\n");
        }
        System.out.println("fuzz: " + tasks + " games in " + FuzzReport.duration(run.duration()) + ", "
                + results.failed() + " failed, " + results.findings().size() + " findings: " + report);
    }

    /**
     * A game of the run: bots play it where its answers are tried, random answers otherwise. A playout catches what the
     * engine throws; this catches what the fuzzer itself throws.
     */
    public static PlayoutResult play(int players, long seed, Playout.Options options) {
        try {
            return options.fillings() > 0
                    ? Playout.play(players, seed, options, ArenaSeat.bots(players, seed), engine -> {
                    })
                    : Playout.play(players, seed, options);
        } catch (Throwable thrown) {
            return PlayoutResult.broken(players, seed, options, Finding.of(Finding.Kind.FUZZER, thrown, "Playout"));
        }
    }

    @SneakyThrows
    private static void cleanTraces(Path traces) {
        if (!Files.isDirectory(traces)) {
            return;
        }
        try (Stream<Path> files = Files.list(traces)) {
            for (val file : files.filter(file -> file.toString().endsWith(".txt")).toList()) {
                Files.delete(file);
            }
        }
    }

    @SneakyThrows
    private static void write(Path file, String text) {
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static String commit(Path root) {
        return git(root, "rev-parse", "--short", "HEAD").stream().findFirst().orElse("unknown");
    }

    // The count of the fix loop's 32-file rule: every changed path but the report's.
    private static int changedFiles(Path root) {
        val lines = git(root, "status", "--porcelain", "--untracked-files=all");
        return (int) lines.stream().filter(line -> !line.endsWith(" fuzzer-report.md")).count();
    }

    private static List<String> git(Path root, String... args) {
        val command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        try {
            val process = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start();
            try (val reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                val lines = reader.lines().filter(line -> !line.isBlank()).toList();
                return process.waitFor() == 0 ? lines : List.of();
            }
        } catch (Exception e) {
            return List.of();
        }
    }
}
