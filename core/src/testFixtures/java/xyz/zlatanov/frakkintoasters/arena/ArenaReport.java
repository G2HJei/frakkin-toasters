package xyz.zlatanov.frakkintoasters.arena;

import lombok.SneakyThrows;
import lombok.val;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Rewrites the block of {@code bot-report.md} between its markers; anything written around it stays.
 */
final class ArenaReport {

    static final String BEGIN = "<!-- arena:begin -->";
    static final String END   = "<!-- arena:end -->";

    private static final String HEADER = """
            # Bot report

            Written by `./gradlew :core:arena` (`agents/bots.md`, "Arena"): seeded games with a player per side, `default`
            the default policy alone, `random` the fuzzer's answers. Notes go outside the markers.

            """;

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    // the kinds of decision listed, the most frequent first
    private static final int               KINDS  = 40;

    record Run(LocalDateTime started, Duration duration, String commit, long firstSeed, int games, String players,
               int rounds, String humans, String cylons, String humanTuning, String cylonTuning, String objective,
               boolean practice, String talk) {
    }

    private ArenaReport() {
    }

    @SneakyThrows
    static void write(Path report, Run run, ArenaTotals totals, String pairs) {
        val existing = Files.exists(report) ? Files.readString(report, StandardCharsets.UTF_8) : HEADER;
        val block = BEGIN + "\n" + block(run, totals, pairs) + END;
        val begin = existing.indexOf(BEGIN);
        val end = existing.indexOf(END);
        val text = begin >= 0 && end > begin
                ? existing.substring(0, begin) + block + existing.substring(end + END.length())
                : existing + block + "\n";
        Files.writeString(report, text, StandardCharsets.UTF_8);
    }

    // the pairs of a run with a baseline (ArenaPairs), null without one
    static String block(Run run, ArenaTotals totals, String pairs) {
        val out = new StringBuilder();
        out.append("## Run\n\n");
        out.append(MINUTE.format(run.started())).append(" at `").append(run.commit()).append("`, ")
                .append(run.games()).append(" games per player count (").append(run.players()).append(", seeds ")
                .append(run.firstSeed()).append(" to ").append(run.firstSeed() + run.games() - 1).append("), ")
                .append(run.objective().toUpperCase(Locale.ROOT)).append(run.practice() ? ", the options recommended for "
                        + "a practice game" : "").append(", humans `").append(run.humans())
                .append(tuned(run.humanTuning())).append("`, Cylons `").append(run.cylons())
                .append(tuned(run.cylonTuning())).append("`, talk `").append(run.talk()).append("`, a cap of ")
                .append(run.rounds())
                .append(" rounds, in ").append(duration(run.duration())).append(".\n\n");

        if (pairs != null) {
            out.append("## Against the baseline\n\nThe same games of an earlier run, seed by seed, in points with their ")
                    .append("standard error:\n\n").append(pairs).append("\n");
        }

        out.append("## Results\n\n");
        out.append("| Players | Games | Humans won | Cylons won | No ending | \"Brig\" stalls | Rounds (mean) | Distance (mean) |\n");
        out.append("|---|---|---|---|---|---|---|---|\n");
        totals.byPlayers().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            val count = entry.getValue();
            out.append("| ").append(entry.getKey())
                    .append(" | ").append(count.games())
                    .append(" | ").append(share(count.humans(), count.games()))
                    .append(" | ").append(share(count.cylons(), count.games()))
                    .append(" | ").append(count.unfinished())
                    .append(" | ").append(count.brigStalls())
                    .append(" | ").append(mean(count.turns(), count.games()))
                    .append(" | ").append(mean(count.distance(), count.games()))
                    .append(" |\n");
        });

        // each objective of the run apart, as "all" plays the four by turns
        out.append("\n## Objectives\n\n");
        out.append("| Objective | Games | Humans won | Cylons won | No ending | \"Brig\" stalls | Rounds (mean) | Distance (mean) |\n");
        out.append("|---|---|---|---|---|---|---|---|\n");
        totals.byObjective().forEach((objective, count) -> out.append("| ").append(objective)
                .append(" | ").append(count.games())
                .append(" | ").append(share(count.humans(), count.games()))
                .append(" | ").append(share(count.cylons(), count.games()))
                .append(" | ").append(count.unfinished())
                .append(" | ").append(count.brigStalls())
                .append(" | ").append(mean(count.turns(), count.games()))
                .append(" | ").append(mean(count.distance(), count.games()))
                .append(" |\n"));

        out.append("\n## Endings\n\n");
        val counts = totals.byPlayers().keySet().stream().sorted().toList();
        out.append("| Ending |");
        counts.forEach(players -> out.append(" ").append(players).append(" |"));
        out.append("\n|---|").append("---|".repeat(counts.size())).append("\n");
        totals.endings().forEach((ending, byPlayers) -> {
            out.append("| ").append(ending.label).append(" |");
            counts.forEach(players -> out.append(" ").append(byPlayers.getOrDefault(players, 0)).append(" |"));
            out.append("\n");
        });

        losses(out, totals);
        actions(out, totals);
        talk(out, totals);
        events(out, totals);

        out.append("\n## Skill checks\n\n");
        out.append("By their stakes when their cards were first asked for: how much better a pass left the humans than ")
                .append("a fail, in resources at 8 (`PositionValue`). A check is flipped where its result would have been another ")
                .append("without the hidden Cylons' cards. The humans' cards changed nothing where the check failed, or passed ")
                .append("without them too.\n\n");
        out.append("| Stakes | Checks | Passed | Partly passed | Cards in (mean) | The humans' (mean) ")
                .append("| Changed nothing | Flipped by hidden Cylons |\n|---|---|---|---|---|---|---|---|\n");
        val ranges = totals.checks();
        for (int range = 0; range < ranges.size(); range++) {
            val from = ArenaTotals.STAKES[range];
            out.append(checkRow(range + 1 < ranges.size()
                    ? String.format(Locale.ROOT, "%.0f to %.0f", from, ArenaTotals.STAKES[range + 1])
                    : String.format(Locale.ROOT, "%.0f and more", from), ranges.get(range)));
        }
        out.append(checkRow("All", ranges.stream().reduce(ArenaTotals.Checks.NONE, ArenaTotals.Checks::plus)));
        out.append("\nThe humans won ").append(String.format(Locale.ROOT, "%.1f%%", 100 * totals.stakesWon()))
                .append(" of the stakes of the checks they wanted to pass.\n");

        out.append("\n## Suspicion\n\n");
        out.append("How suspect the human bots found the players who were hidden Cylons and those who were humans, ")
                .append("once a turn each (`Suspicion`), by the round.\n\n");
        out.append("| Rounds | Hidden Cylons (mean) | Humans (mean) | Readings |\n|---|---|---|---|\n");
        val suspicion = totals.suspicion();
        for (int bucket = 0; bucket < suspicion.length; bucket++) {
            val first = bucket * ArenaGame.ROUNDS_PER_BUCKET + 1;
            val label = bucket + 1 < suspicion.length ? first + " to " + (first + ArenaGame.ROUNDS_PER_BUCKET - 1)
                    : first + " on";
            val row = suspicion[bucket];
            out.append("| ").append(label)
                    .append(" | ").append(fraction(row[0], row[1]))
                    .append(" | ").append(fraction(row[2], row[3]))
                    .append(" | ").append((long) (row[1] + row[3]))
                    .append(" |\n");
        }

        out.append("\n## Cylons\n\n");
        out.append("The players who held a \"You Are a Cylon\" card (a Cylon Leader not counted): how many revealed, ")
                .append("how many of them at their execution, and how many were sent to the \"Brig\" while hidden.\n\n");
        out.append("| Hidden Cylons | Revealed | At their execution | Never revealed | Sent to the \"Brig\" while hidden ")
                .append("| Of those, revealed later |\n|---|---|---|---|---|---|\n");
        val cylons = totals.cylons();
        out.append("| ").append(cylons.hidden())
                .append(" | ").append(share(cylons.revealed(), cylons.hidden()))
                .append(" | ").append(share(cylons.executed(), cylons.hidden()))
                .append(" | ").append(share(cylons.hidden() - cylons.revealed(), cylons.hidden()))
                .append(" | ").append(share(cylons.brigged(), cylons.hidden()))
                .append(" | ").append(share(cylons.briggedRevealed(), cylons.brigged()))
                .append(" |\n\n");
        out.append("The reveals by the reason of the bot's answer (its numbers left out; `").append(ArenaGame.EXECUTED)
                .append("` for the reveal an execution brings, `").append(ArenaGame.UNRECORDED)
                .append("` where no bot answered), with the round and the distance they came at, and how often the ")
                .append("Cylons won in the turn of the reveal:\n\n");
        out.append("| Reason | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |\n|---|---|---|---|---|\n");
        totals.revealsByReason().entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, ArenaTotals.Reveals> entry) -> -entry.getValue().reveals())
                        .thenComparing(Map.Entry::getKey))
                .forEach(entry -> out.append(revealRow(entry.getKey(), entry.getValue())));
        out.append("\n| Power | Reveals | Round (mean) | Distance (mean) | Cylons won that turn |\n|---|---|---|---|---|\n");
        totals.revealsByPower().forEach((card, reveals) -> out.append(revealRow(card.name(), reveals)));

        out.append("\n## Findings\n\n");
        val findings = totals.results().findings();
        val stops = totals.stops();
        if (findings.isEmpty()) {
            out.append("None.\n");
        } else {
            out.append("The fuzzer's findings in these games; a NO_END where every human sits in the \"Brig\" is the valid stall ")
                    .append("(").append(stops.size()).append(" other stops).\n\n");
            out.append("| ID | Kind | Summary | Example |\n|---|---|---|---|\n");
            for (val finding : findings) {
                val game = totals.results().example(finding.id());
                out.append("| ").append(finding.id()).append(" | ").append(finding.kind()).append(" | ")
                        .append(cell(finding.summary())).append(" | `./gradlew :core:arena -Pplayers=")
                        .append(game.players()).append(" -Pseed=").append(game.seed()).append("` |\n");
            }
            if (!stops.isEmpty()) {
                out.append("\nThe games that stopped otherwise:\n\n");
                stops.forEach(stop -> out.append("- ").append(cell(stop)).append("\n"));
            }
        }

        out.append("\n## Fallbacks\n\n");
        if (totals.fallbackCount() == 0) {
            out.append("None.\n");
        } else {
            out.append(totals.fallbackCount()).append(" in all: a policy threw or answered something unlisted, or the ")
                    .append("engine refused a bot's answer.\n\n");
            out.append("| What | Count | Examples |\n|---|---|---|\n");
            totals.fallbackCounts().forEach((key, count) -> {
                out.append("| ").append(cell(key)).append(" | ").append(count).append(" | ");
                totals.fallbacks().get(key).forEach(example -> out.append(example.players()).append("p seed ")
                        .append(example.seed()).append(" seat ").append(example.seat()).append(", ")
                        .append(cell(example.kind())).append(": ").append(cell(truncate(example.why()))).append("<br>"));
                out.append(" |\n");
            });
        }

        out.append("\n## Decisions\n\n");
        val decisions = totals.decisions();
        val total = decisions.values().stream().flatMap(policies -> policies.values().stream())
                .mapToLong(Integer::longValue).sum();
        val byDefault = decisions.values().stream().flatMap(policies -> policies.entrySet().stream())
                .filter(entry -> entry.getKey().endsWith(" default"))
                .mapToLong(Map.Entry::getValue).sum();
        out.append(total).append(" bot answers, ").append(share(byDefault, total))
                .append(" of them by the default policy. The ").append(KINDS)
                .append(" most frequent kinds (D a decision on that action, C a choice among those events):\n\n");
        out.append("| Kind | Answers | By policy |\n|---|---|---|\n");
        decisions.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, Map<String, Integer>> entry) ->
                        -entry.getValue().values().stream().mapToLong(Integer::longValue).sum()))
                .limit(KINDS)
                .forEach(entry -> {
                    val count = entry.getValue().values().stream().mapToLong(Integer::longValue).sum();
                    out.append("| ").append(cell(entry.getKey())).append(" | ").append(count).append(" | ");
                    entry.getValue().forEach((policy, answers) -> out.append(policy).append(" ").append(answers)
                            .append("<br>"));
                    out.append(" |\n");
                });
        defaults(out, decisions);

        out.append("\n## Time\n\n");
        out.append("| | Median | 99th percentile | Most |\n|---|---|---|---|\n");
        out.append(timeRow("A bot's answer", totals.answerTime()));
        out.append(timeRow("Folding its log", totals.foldTime()));
        out.append("\n");
        return out.toString();
    }

    // Every kind the default policy answered, the most frequent first: what the policies leave to it.
    private static void defaults(StringBuilder out, Map<String, Map<String, Integer>> decisions) {
        out.append("\nThe kinds the default policy answered, with the share of the kind's answers it gave:\n\n");
        out.append("| Kind | By the default policy | Of the kind |\n|---|---|---|\n");
        decisions.entrySet().stream()
                .map(entry -> Map.entry(entry.getKey(), new long[]{
                        entry.getValue().entrySet().stream().filter(policy -> policy.getKey().endsWith(" default"))
                                .mapToLong(Map.Entry::getValue).sum(),
                        entry.getValue().values().stream().mapToLong(Integer::longValue).sum()}))
                .filter(entry -> entry.getValue()[0] > 0)
                .sorted(Comparator.comparingLong((Map.Entry<String, long[]> entry) -> -entry.getValue()[0])
                        .thenComparing(Map.Entry::getKey))
                .forEach(entry -> out.append("| ").append(cell(entry.getKey())).append(" | ")
                        .append(entry.getValue()[0]).append(" | ").append(share(entry.getValue()[0], entry.getValue()[1]))
                        .append(" |\n"));
    }

    // What the games spent per game, with the events that cost the most of each: where a side's play leaks.
    private static void losses(StringBuilder out, ArenaTotals totals) {
        val games = Math.max(1, totals.games());
        val byWhat = new TreeMap<String, Map<String, Long>>();
        totals.losses().forEach((key, amount) -> {
            val in = key.indexOf(ArenaGame.IN);
            byWhat.computeIfAbsent(key.substring(0, in), ignored -> new TreeMap<>())
                    .merge(key.substring(in + 1), amount, Long::sum);
        });
        out.append("\n## Losses\n\n");
        out.append("Per game, each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards ")
                .append("drawn and the players sent to the \"Brig\", by the events they happened in (the closest first, ")
                .append("`<` the event it ran in), the ").append(LOSS_CAUSES).append(" largest of each.\n\n");
        out.append("| What | Per game | In |\n|---|---|---|\n");
        byWhat.forEach((resource, causes) -> {
            val total = causes.values().stream().mapToLong(Long::longValue).sum();
            out.append("| ").append(resource).append(" | ").append(String.format(Locale.ROOT, "%.2f", (double) total / games))
                    .append(" | ");
            causes.entrySet().stream()
                    .sorted(Comparator.comparingLong((Map.Entry<String, Long> entry) -> -entry.getValue()))
                    .limit(LOSS_CAUSES)
                    .forEach(entry -> out.append(cell(entry.getKey())).append(" ")
                            .append(String.format(Locale.ROOT, "%.2f", (double) entry.getValue() / games)).append("<br>"));
            out.append(" |\n");
        });
        out.append("\nThe losses that emptied a resource, in the games that ended with it at 0:\n\n");
        out.append("| Resource and loss | Games |\n|---|---|\n");
        totals.emptied().entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<String, Integer> entry) -> -entry.getValue())
                        .thenComparing(Map.Entry::getKey))
                .limit(EMPTIED)
                .forEach(entry -> out.append("| ").append(cell(entry.getKey())).append(" | ").append(entry.getValue())
                        .append(" |\n"));
    }

    // How often the events of the game ran per game: how the play goes, its jumps, launches and attacks.
    private static void events(StringBuilder out, ArenaTotals totals) {
        val games = Math.max(1, totals.games());
        out.append("\n## Events\n\nPer game, the ").append(EVENTS).append(" most frequent:\n\n");
        out.append("| Event | Per game |\n|---|---|\n");
        totals.events().entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, Long> entry) -> -entry.getValue())
                        .thenComparing(Map.Entry::getKey))
                .limit(EVENTS)
                .forEach(entry -> out.append("| ").append(entry.getKey()).append(" | ")
                        .append(String.format(Locale.ROOT, "%.2f", (double) entry.getValue() / games)).append(" |\n"));
    }

    // What the bots did with their actions, per game: each action, a viper's activation by its kind, or none taken.
    private static void actions(StringBuilder out, ArenaTotals totals) {
        out.append("\n## Actions\n\nPer game, what the humans and the Cylons did with their actions (an action's ")
                .append("decision, its option, a viper's activation by its kind), the ").append(ACTIONS)
                .append(" most frequent; `").append(ArenaGame.NO_ACTION).append("` where the bot let one go:\n\n");
        out.append("| Action | Humans | Cylons |\n|---|---|---|\n");
        bySide(out, totals, totals.actions(), ACTIONS);
    }

    // What the bots said, per game.
    private static void talk(StringBuilder out, ArenaTotals totals) {
        if (totals.lines().isEmpty()) {
            return;
        }
        out.append("\n## Talk\n\nPer game, the lines of the human bots and of the hidden Cylons:\n\n");
        out.append("| Line | Humans | Cylons |\n|---|---|---|\n");
        bySide(out, totals, totals.lines(), Integer.MAX_VALUE);
        out.append("\nWhat came of them. A pledge short of cards in a passed check had enough in without them. The cards a "
                + "player named as he played them were there or weren't. An order counts where it went to a player who had "
                + "asked for it, by what he then did with it. A claim counts by what the player named really was:\n\n");
        out.append("| Word | Humans | Cylons |\n|---|---|---|\n");
        bySide(out, totals, totals.words(), Integer.MAX_VALUE);
    }

    // The counts of a "side|what" map per game, the most frequent first.
    private static void bySide(StringBuilder out, ArenaTotals totals, Map<String, Long> counted, int most) {
        val games = Math.max(1, totals.games());
        val bySide = new TreeMap<String, long[]>();
        counted.forEach((key, count) -> {
            val at = key.indexOf(ArenaGame.IN);
            val counts = bySide.computeIfAbsent(key.substring(at + 1), ignored -> new long[2]);
            counts[key.startsWith("humans") ? 0 : 1] += count;
        });
        bySide.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, long[]> entry) -> -entry.getValue()[0] - entry.getValue()[1])
                        .thenComparing(Map.Entry::getKey))
                .limit(most)
                .forEach(entry -> out.append("| ").append(entry.getKey()).append(" | ")
                        .append(String.format(Locale.ROOT, "%.2f", (double) entry.getValue()[0] / games)).append(" | ")
                        .append(String.format(Locale.ROOT, "%.2f", (double) entry.getValue()[1] / games)).append(" |\n"));
    }

    private static final int ACTIONS     = 40;
    private static final int EVENTS      = 60;
    private static final int LOSS_CAUSES = 8;
    private static final int EMPTIED     = 12;

    private static String tuned(String overrides) {
        return overrides == null || overrides.isBlank() ? "" : " " + overrides;
    }

    private static String checkRow(String label, ArenaTotals.Checks checks) {
        return "| " + label + " | " + checks.checks() + " | " + share(checks.passed(), checks.checks()) + " | "
                + share(checks.partial(), checks.checks()) + " | "
                + String.format(Locale.ROOT, "%.2f", (double) checks.cards() / Math.max(1, checks.checks())) + " | "
                + String.format(Locale.ROOT, "%.2f", (double) checks.humanCards() / Math.max(1, checks.checks())) + " | "
                + share(checks.needless(), checks.humanCards()) + " | " + share(checks.flipped(), checks.checks()) + " |\n";
    }

    private static String revealRow(String label, ArenaTotals.Reveals reveals) {
        return "| " + cell(label) + " | " + reveals.reveals() + " | " + mean(reveals.rounds(), reveals.reveals()) + " | "
                + mean(reveals.distance(), reveals.reveals()) + " | " + share(reveals.won(), reveals.reveals()) + " |\n";
    }

    private static String timeRow(String label, Histogram histogram) {
        return "| " + label + " | " + millis(histogram.percentile(0.5)) + " | " + millis(histogram.percentile(0.99))
                + " | " + millis(histogram.maxNanos()) + " |\n";
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.2f ms", nanos / 1_000_000.0);
    }

    private static String share(long part, long whole) {
        return whole == 0 ? "-" : String.format(Locale.ROOT, "%d (%.0f%%)", part, 100.0 * part / whole);
    }

    private static String mean(long sum, int count) {
        return count == 0 ? "-" : String.format(Locale.ROOT, "%.1f", (double) sum / count);
    }

    private static String fraction(double sum, double count) {
        return count == 0 ? "-" : String.format(Locale.ROOT, "%.2f", sum / count);
    }

    private static String truncate(String text) {
        return text.length() > 160 ? text.substring(0, 157) + "..." : text;
    }

    private static String cell(String text) {
        return text.replace("|", "\\|").replace("\n", " ");
    }

    static String duration(Duration duration) {
        val seconds = duration.toSeconds();
        return seconds < 60 ? seconds + " s" : seconds / 60 + " min " + seconds % 60 + " s";
    }
}
