package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.arena.ArenaSeat;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.fuzz.Finding.Kind.CRASH;
import static xyz.zlatanov.frakkintoasters.fuzz.Finding.Kind.FUZZER;
import static xyz.zlatanov.frakkintoasters.fuzz.Finding.Kind.NO_ANSWER;
import static xyz.zlatanov.frakkintoasters.fuzz.Finding.Kind.RESTORE;

// Two rounds from the scripted start. What the engine does wrong doesn't fail this test (the fuzzer's run reports it),
// so an open finding never turns the build red: only the fuzzer's own findings and a restore that differs do.
class PlayoutTest {

    // Without the probes: an engine bug they hit would end the game early (ProbeTest covers them).
    private static final Playout.Options TWO_ROUNDS = Playout.Options.defaults()
            .withRoundCap(2)
            .withProbeChance(0)
            .withFirstEvent(ScriptedTurns.firstEvent());

    @Test
    void theSameSeedPlaysTheSameGame() {
        val first = Playout.play(3, ScriptedTurns.SEED, TWO_ROUNDS);
        val second = Playout.play(3, ScriptedTurns.SEED, TWO_ROUNDS);

        assertTrue(first.inputCount() > 50, "played " + first.inputCount() + " inputs");
        assertEquals(first.inputs(), second.inputs());
        // the details hold the stacks, which end in this test's lines
        assertEquals(first.findings().stream().map(Finding::id).toList(),
                second.findings().stream().map(Finding::id).toList());
    }

    @Test
    void theFuzzerItselfFindsNothingAndTheRestoredGamesMatch() {
        val result = Playout.play(3, ScriptedTurns.SEED, TWO_ROUNDS);

        assertEquals(List.of(), result.findings().stream()
                .filter(finding -> Set.of(FUZZER, RESTORE).contains(finding.kind()))
                .map(Finding::summary)
                .toList());
    }

    // A probe at every decision: whatever the engine does with them, the same seed probes the same way.
    @Test
    void theSameSeedProbesTheSameWay() {
        val probing = TWO_ROUNDS.withProbeChance(1);

        val first = Playout.play(3, ScriptedTurns.SEED, probing);
        val second = Playout.play(3, ScriptedTurns.SEED, probing);

        assertTrue(first.inputs().stream().anyMatch(input -> input.contains(": probe ")));
        assertEquals(first.inputs(), second.inputs());
        assertEquals(first.findings().stream().map(Finding::id).toList(),
                second.findings().stream().map(Finding::id).toList());
        assertEquals(List.of(), first.findings().stream()
                .filter(finding -> finding.kind() == FUZZER)
                .map(Finding::summary)
                .toList());
    }

    // The engine passes for the seats' toggles, which the restored games are given too, and the same seed passes the same.
    @Test
    void theSameSeedPassesTheSameWay() {
        val passing = TWO_ROUNDS.withAutoPass(true).withFullTrace(true);

        val first = Playout.play(3, ScriptedTurns.SEED, passing);
        val second = Playout.play(3, ScriptedTurns.SEED, passing);

        assertEquals(first.inputs(), second.inputs());
        // the toggles draw from a Random of their own, so only the passes tell the games apart
        assertNotEquals(Playout.play(3, ScriptedTurns.SEED, TWO_ROUNDS.withFullTrace(true)).inputs(), first.inputs());
        assertEquals(List.of(), first.findings().stream()
                .filter(finding -> Set.of(FUZZER, RESTORE).contains(finding.kind()))
                .map(Finding::summary)
                .toList());
    }

    // Every answer of every pause is tried on a copy, which the game the bots play doesn't notice.
    @Test
    void tryingTheAnswersLeavesTheGameAlone() {
        val options = Playout.Options.smart().withRoundCap(1).withFirstEvent(ScriptedTurns.firstEvent()).withFillings(0);

        val plain = botGame(options);
        val tried = botGame(options.withFillings(4));

        assertTrue(plain.inputCount() > 30, "played " + plain.inputCount() + " inputs");
        assertEquals(0, plain.tried());
        assertTrue(tried.tried() > 2L * tried.inputCount(), "tried " + tried.tried() + " answers");
        assertEquals(plain.inputs(), tried.inputs());
        assertEquals(plain.digest(), tried.digest());
        assertTrue(tried.eventTypes().size() > plain.eventTypes().size(), "the copies' events count as run");
        assertEquals(List.of(), tried.findings().stream()
                .filter(finding -> Set.of(FUZZER, RESTORE).contains(finding.kind()))
                .map(Finding::summary)
                .toList());
    }

    // One option crashes, and the other leads to a decision without an answer: both are found before anybody chooses.
    @Test
    void aFindingOnACopySaysWhatWasTriedAndFailsAgain() {
        val options = Playout.Options.smart().withRepro(true).withFirstEvent(new ScriptEvent(allOf(
                one(single(new NoOpEvent(1)), single(new MoveEvent(1, Location.ARMORY, null))),
                single(new PlayerDecisionEvent<>(2, MoveEvent.class)))));

        val findings = Playout.play(3, 1, options).findings();

        assertEquals(List.of(CRASH, NO_ANSWER), findings.stream().map(Finding::kind).sorted().toList());
        for (val finding : findings) {
            val tried = finding.pause().inputs().getLast();
            assertTrue(tried.startsWith("tried on a copy: p1: choose"), tried);
            assertEquals(finding.kind() == CRASH, tried.contains("MoveEvent"), tried);
            assertThrows(AssertionError.class, finding.pause().repro()::check, finding.summary());
        }
    }

    private static PlayoutResult botGame(Playout.Options options) {
        return Playout.play(3, ScriptedTurns.SEED, options, ArenaSeat.bots(3, ScriptedTurns.SEED), engine -> {
        });
    }

    // The repro of a finding holds the journal at its pause, and keeping it changes nothing in the game.
    @Test
    void theReprosChangeNothingInTheGame() {
        val plain = Playout.play(3, ScriptedTurns.SEED, TWO_ROUNDS.withProbeChance(1));
        val withRepros = Playout.play(3, ScriptedTurns.SEED, TWO_ROUNDS.withProbeChance(1).withRepro(true));

        assertEquals(plain.inputs(), withRepros.inputs());
        for (val finding : withRepros.findings()) {
            assertNotNull(finding.pause().repro(), finding.summary());
            assertDoesNotThrow(finding.pause().repro()::restore, finding.summary());
        }
    }

    @Test
    void aSeedChangesTheGame() {
        val one = Playout.play(3, 1, TWO_ROUNDS);
        val other = Playout.play(3, 2, TWO_ROUNDS);

        assertTrue(!one.inputs().equals(other.inputs()));
    }
}
