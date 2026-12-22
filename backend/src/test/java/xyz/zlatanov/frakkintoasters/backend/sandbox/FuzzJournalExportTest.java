package xyz.zlatanov.frakkintoasters.backend.sandbox;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import xyz.zlatanov.frakkintoasters.fuzz.Finding;
import xyz.zlatanov.frakkintoasters.fuzz.FuzzRun;
import xyz.zlatanov.frakkintoasters.fuzz.MixedOptions;
import xyz.zlatanov.frakkintoasters.fuzz.Playout;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Turns a finding of the fuzzer into a regression journal: {@code ./gradlew :backend:test --tests
 * '*FuzzJournalExportTest' -DfuzzJournal=4:117} plays seed 117 with 4 players and writes
 * {@code journals/fuzz-4p-117.json}: the journal at the pause before the finding, the input that failed there and what
 * it has to do once the bug is fixed. The finding is the one that stopped the game, else the game's first; add its ID
 * to pick another ({@code 4:117:F-1c2d3e}). An Earth or Ionian game adds its objective ({@code 4:135:EARTH}, written to
 * {@code fuzz-4p-135-earth.json}). It runs only when asked, like {@code -DwriteExampleJournal}.
 */
@EnabledIfSystemProperty(named = "fuzzJournal", matches = ".+")
class FuzzJournalExportTest {

    @Test
    void writesTheFindingAsARegressionJournal() {
        val parts = System.getProperty("fuzzJournal").split(":");
        val players = Integer.parseInt(parts[0].strip());
        val seed = Long.parseLong(parts[1].strip());
        val rest = Arrays.stream(parts).skip(2).map(String::strip).toList();
        val objective = rest.stream().filter(part -> !part.startsWith("F-")).findFirst()
                .map(part -> ObjectiveCard.valueOf(part.toUpperCase())).orElse(ObjectiveCard.KOBOL);
        val id = rest.stream().filter(part -> part.startsWith("F-")).findFirst();
        val result = FuzzRun.play(players, seed, Playout.Options.smart().withObjective(objective)
                .withGameOptions(MixedOptions.of(players, seed)).withRepro(true));
        val finding = id.isPresent()
                ? result.findings().stream().filter(f -> f.id().equals(id.get())).findFirst().orElse(null)
                : result.stoppedBy() != null ? result.stoppedBy() : result.findings().stream().findFirst().orElse(null);
        assertNotNull(finding, "No such finding in " + players + "p seed " + seed + ": " + result.findings().stream()
                .map(Finding::id).toList());
        val repro = finding.pause() == null ? null : finding.pause().repro();
        assertNotNull(repro, finding.id() + " has no journal: it came before the game started");
        val file = RegressionJournals.DIRECTORY.resolve("fuzz-" + players + "p-" + seed
                + (objective == ObjectiveCard.KOBOL ? "" : "-" + objective.name().toLowerCase()) + ".json");

        RegressionJournals.write(file, repro, finding.id() + " " + finding.kind() + ": " + finding.summary());

        val written = RegressionJournals.repro(file);
        if (written.expect() != null) {
            // Until the fix, RegressionJournalsTest fails on it.
            assertThrows(AssertionError.class, written::check, file + " doesn't reproduce " + finding.id());
        }
        System.out.println("Wrote " + file + " for " + finding.id() + " " + finding.kind() + ": " + finding.summary());
    }
}
