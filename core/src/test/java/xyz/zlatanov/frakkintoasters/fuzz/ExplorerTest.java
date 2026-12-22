package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.fuzz.Explorer.Problem;
import xyz.zlatanov.frakkintoasters.fuzz.Finding.Kind;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;

class ExplorerTest {

    private static final long     SEED        = 7;
    private static final Followup NOTHING     = single(new NoOpEvent(1));
    private static final Followup A_CHARACTER = single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class));
    // nobody has a character yet, so nobody can move: neither when asked to nor by a queued event
    private static final Followup A_MOVE      = single(new PlayerDecisionEvent<>(1, MoveEvent.class));
    private static final Followup MOVES       = single(new MoveEvent(1, Location.ARMORY, null));

    private final List<Problem> problems = new ArrayList<>();

    @Test
    void everyAnswerIsTriedAndTheGameStaysAtItsPause() {
        val engine = ScriptedTurns.start();
        val before = Twins.State.of(engine);

        val explorer = explorer(engine, ScriptedTurns.SEED);
        val stuck = explorer.explore(engine, engine.pendingInput().orElseThrow());

        assertTrue(stuck.isEmpty());
        assertEquals(List.of(), problems);
        assertTrue(explorer.tried() > 10, "every character, " + explorer.tried() + " tried");
        assertTrue(explorer.eventTypes().contains("SelectCharacterEvent"));
        assertEquals(List.of(), Twins.differences(before, Twins.State.of(engine)));
    }

    // A crash behind one option hides from a game that takes the other.
    @Test
    void anAnswerThatCrashesIsAProblemOfThePause() {
        val engine = start(allOf(one(NOTHING, MOVES), A_CHARACTER));

        val stuck = explorer(engine, SEED).explore(engine, engine.pendingInput().orElseThrow());

        assertTrue(stuck.isEmpty());
        val problem = onlyProblem(Kind.CRASH);
        assertSame(engine, problem.at());
        assertEquals(new Explorer.Answer(1, MOVES, null), problem.answer());
        assertThrows(AssertionError.class, repro(problem)::check);
    }

    @Test
    void anAnswerThatLeadsToAPauseWithoutOneIsAProblemAfterIt() {
        val engine = start(allOf(one(NOTHING, A_CHARACTER), single(new PlayerDecisionEvent<>(2, MoveEvent.class))));

        val stuck = explorer(engine, SEED).explore(engine, engine.pendingInput().orElseThrow());

        assertTrue(stuck.isEmpty(), "the pause itself has answers");
        val problem = problems.getFirst();
        assertEquals(Kind.NO_ANSWER, problem.finding().kind());
        assertNotSame(engine, problem.at());
        assertNotNull(problem.before());
        assertThrows(AssertionError.class, repro(problem)::check);
    }

    @Test
    void anOptionWhoseDecisionHasNoAnswerIsDead() {
        val engine = start(allOf(one(NOTHING, A_MOVE), A_CHARACTER));

        val stuck = explorer(engine, SEED).explore(engine, engine.pendingInput().orElseThrow());

        assertTrue(stuck.isEmpty());
        assertEquals(new Explorer.Answer(1, A_MOVE, null), onlyProblem(Kind.DEAD_OPTION).answer());
    }

    @Test
    void aPauseWithoutAnAnswerIsStuck() {
        val engine = start(A_MOVE);

        val stuck = explorer(engine, SEED).explore(engine, engine.pendingInput().orElseThrow());

        assertEquals(Optional.of(Kind.NO_ANSWER), stuck.map(Finding::kind));
    }

    // The answers of an option's decision are tried with the option, so not again once a player took it.
    @Test
    void aDecisionTriedWithItsOptionIsNotTriedAgain() {
        val engine = start(allOf(one(NOTHING, A_CHARACTER), A_CHARACTER));
        val explorer = explorer(engine, SEED);
        explorer.explore(engine, engine.pendingInput().orElseThrow());
        val tried = explorer.tried();

        engine.choose(1, A_CHARACTER);
        explorer.explore(engine, engine.pendingInput().orElseThrow());

        assertTrue(tried > 10);
        assertEquals(tried, explorer.tried());
    }

    private Problem onlyProblem(Kind kind) {
        assertEquals(List.of(kind), problems.stream().map(problem -> problem.finding().kind()).toList());
        return problems.getFirst();
    }

    private static Repro repro(Problem problem) {
        return new Repro(problem.at().journal(), SEED, problem.answer().player(), problem.answer().option(),
                problem.answer().event(), problem.expect());
    }

    // Without the probes and mutations, whose inputs are random.
    private Explorer explorer(GameEngine engine, long seed) {
        return new Explorer(seed, Playout.Options.smart().withProbeChance(0).withMutationChance(0),
                () -> Optional.of(GameEngine.restore(engine.journal(), seed)), problems::add);
    }

    private static GameEngine start(Followup script) {
        return TestEngines.start(3, SEED, new ScriptEvent(script));
    }
}
