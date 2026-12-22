package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.SecretTestEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameEnded;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.engine.journal.Journal.ROOT_SCOPE;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;

// A game of three, whose hours the test counts from its start.
class ResponseTest {

    private static final Instant  START      = Instant.parse("2026-12-22T12:00:00Z");
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private final List<Instant> times = new ArrayList<>();
    private       GameEngine    engine;

    @Test
    void theDecisionsAPlayerAnswersInARowAreOneResponse() {
        start(asks(1), asks(1), asks(2), asks(1));

        at(5, () -> submit(new NoOpEvent(1)));
        at(6, () -> submit(new NoOpEvent(1)));
        at(9, () -> submit(new NoOpEvent(2)));
        at(10, () -> submit(new NoOpEvent(1)));

        assertResponses(response(1, 0, 6), response(2, 6, 9), response(1, 9, 10));
    }

    @Test
    void whoeverIsAskedAtOnceRespondsOnHisOwn() {
        start(single(new SimultaneousDecisionsEvent(List.of(
                new PlayerDecisionEvent<>(1, SecretTestEvent.class), new PlayerDecisionEvent<>(2, SecretTestEvent.class),
                new PlayerDecisionEvent<>(1, SecretTestEvent.class)))));

        at(1, () -> submit(new SecretTestEvent(1, false)));
        at(3, () -> submit(new SecretTestEvent(1, false)));
        at(8, () -> submit(new SecretTestEvent(2, false)));

        assertResponses(response(1, 0, 3), response(2, 0, 8));
    }

    @Test
    void aChoiceIsAResponseToo() {
        val option = single(new NoOpEvent(3));
        start(one(option, NONE), asks(1));

        at(4, () -> engine.choose(3, option));
        at(6, () -> submit(new NoOpEvent(1)));

        assertResponses(response(3, 0, 4), response(1, 4, 6));
    }

    // Or the host, who asks whom a slow game waits for, would make that player look fast.
    @Test
    void theHostsRevealLeavesTheWaitAsItIs() {
        start(single(new PlayerDecisionEvent<>(2, SecretTestEvent.class)));

        at(20, () -> engine.revealWaitedFor(1));
        at(24, () -> submit(new SecretTestEvent(2, false)));

        assertResponses(response(2, 0, 24));
    }

    @Test
    void anUndoBeginsTheWaitAnew() {
        start(single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class)), asks(2));
        at(5, () -> submit(new SelectCharacterEvent(1, SAUL_TIGH)));

        undo(7);
        at(8, () -> submit(new SelectCharacterEvent(1, LAURA_ROSLIN)));
        at(10, () -> submit(new NoOpEvent(2)));

        assertResponses(response(1, 7, 8), response(2, 8, 10));
    }

    // Player 1's new toggles pass what he was asked five hours before, player 2's what he never saw asked.
    @Test
    void whatTheEngineAnswersIsAResponseOnlyWhereItWaitedForThePlayer() {
        val journal = new Journal();
        val first = journal.openScope(new NoOpEvent(1), 1, ROOT_SCOPE);
        journal.closeScope(all(asks(1), asks(2)));
        val before = journal.size();
        journal.recordAutoPass(first);
        journal.openScope(new NoOpEvent(1), 1, first);
        journal.closeScope(NONE);
        journal.recordAutoPass(first);
        journal.openScope(new NoOpEvent(2), 2, first);
        journal.record(new GameEnded(CYLONS, List.of()));
        journal.closeScope(NONE);
        for (int entry = 0; entry < journal.size(); entry++) {
            times.add(START.plus(Duration.ofHours(entry < before ? 0 : 5)));
        }

        assertEquals(List.of(response(1, 0, 5)), Response.of(journal, times));
    }

    @Test
    void aWaitSinceAnUnknownTimeCountsForNothing() {
        start(single(new PlayerDecisionEvent<>(1, SecretTestEvent.class)), asks(2));
        times.replaceAll(ignored -> null);

        at(3, () -> engine.revealWaitedFor(1));
        at(5, () -> submit(new SecretTestEvent(1, false)));
        at(9, () -> submit(new NoOpEvent(2)));

        assertResponses(response(2, 5, 9));
    }

    private static Followup asks(int player) {
        return single(new PlayerDecisionEvent<>(player, NoOpEvent.class));
    }

    private void start(Followup... script) {
        val followups = new ArrayList<>(List.of(script));
        followups.add(CYLONS_WIN);
        engine = TestEngines.start(3, 1, new ScriptEvent(all(followups.toArray(Followup[]::new))));
        stored(0);
    }

    private void at(int hour, Runnable command) {
        command.run();
        stored(hour);
    }

    // it goes back past the entries whose times go with them
    private void undo(int hour) {
        val kept = engine.undo(1, Set.of());
        times.subList(kept, times.size()).clear();
        stored(hour);
    }

    private void stored(int hour) {
        while (times.size() < engine.journal().size()) {
            times.add(START.plus(Duration.ofHours(hour)));
        }
    }

    private void submit(PlayerEvent event) {
        engine.submit(event.playerNumber(), event);
    }

    private static Response response(int seat, int asked, int answered) {
        return new Response(seat, START.plus(Duration.ofHours(asked)), START.plus(Duration.ofHours(answered)));
    }

    private void assertResponses(Response... responses) {
        assertEquals(List.of(responses), Response.of(engine.journal(), times));
    }
}
