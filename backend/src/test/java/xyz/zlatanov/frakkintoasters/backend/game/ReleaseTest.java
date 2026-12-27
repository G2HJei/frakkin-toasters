package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.Randomness;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;

// Which games stay in memory while nobody has them open, as nobody has here (MemoryLiveTest: the connections).
class ReleaseTest extends BackendTest {

    private static final Followup WAITS = single(new PlayerDecisionEvent<>(1, NoOpEvent.class));

    @Autowired
    GameSessions sessions;
    @Autowired
    GameBundles  bundles;

    private UUID host;

    @BeforeEach
    void createHost() {
        host = createUser("host");
    }

    @Test
    void aRunningGameStays() {
        val game = started(bundles.create("running", host), WAITS);

        sessions.releaseAll();

        assertTrue(sessions.cached(game).isPresent());
    }

    @Test
    void anEndedGameGoesAndComesBackFromItsJournal() {
        val game = started(bundles.create("ended", host), single(new CylonsWinEvent()));

        sessions.release(game);

        assertTrue(sessions.cached(game).isEmpty());
        sessions.journal(game);
        assertEquals(new Finished(CYLONS), sessions.cached(game).orElseThrow().engine().status(1));
    }

    @Test
    void anAbandonedGameKeptForAReportComesBackAbandoned() {
        val game = started(bundles.create("abandoned", host), WAITS);
        jdbc.sql("INSERT INTO problem_report (game_bundle_id, user_id, sequence, text, created_at) VALUES (:game, :user, 1, 'It froze', now())")
                .param("game", game)
                .param("user", host)
                .update();
        sessions.abandon(game);

        sessions.releaseAll();

        assertTrue(sessions.cached(game).isEmpty());
        sessions.journal(game);
        assertTrue(sessions.cached(game).orElseThrow().closed());
    }

    @Test
    void aSandboxGoesWhileItRuns() {
        val sandbox = started(bundles.createSandbox("sandbox", host), WAITS);

        sessions.releaseAll();

        assertTrue(sessions.cached(sandbox).isEmpty());
    }

    private UUID started(UUID game, Followup script) {
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1), new ScriptEvent(script)));
        return game;
    }
}
