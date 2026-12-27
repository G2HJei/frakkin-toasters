package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.engine.AnytimeTestEvent;
import xyz.zlatanov.frakkintoasters.engine.FailingEvent;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.engine.SecretTestEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.WaitRevealed;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Waiting;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.WaitRevealedLog;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

// The scripted turns answer every pause, so the sessions ask for every answer, as the engine in memory does.
@TestPropertySource(properties = "frakkin.take-only-answers=false")
@RecordApplicationEvents
class GameSessionsTest extends BackendTest {

    @Autowired
    GameSessions      sessions;
    @Autowired
    GameBundles       bundles;
    @Autowired
    Participants      participants;
    @Autowired
    JournalCodec      codec;
    @Autowired
    ApplicationEvents events;

    private UUID host;
    private UUID game;

    @BeforeEach
    void createGame() {
        host = createUser("host");
        game = bundles.create("test", host);
    }

    // As in a sandbox: back to the pause before, which asks for a character, with the trace of the host's seat stored.
    @Test
    void theHostUndoesAStandardGameAndNobodyElseDoes() {
        val inMemory = ScriptedTurns.start();
        sessions.start(game, ScriptedTurns.start());
        val firstPause = snapshot();
        val rowsBefore = rows();
        assertInstanceOf(Accepted.class, send(ScriptedTurns.inputs().getFirst().apply(inMemory.view())));
        val token = sessions.status(game, Viewer.player(2)).token();

        val refused = (Rejected) sessions.undo(game, Viewer.player(2), createUser("other"), token);
        assertEquals(Reason.INVALID, refused.reason());
        assertInstanceOf(Accepted.class, sessions.undo(game, Viewer.player(1), host, token));

        sessions.evict(game);
        assertEquals(firstPause, snapshot());
        assertEquals(rowsBefore + 1, rows());
        assertEquals(new Undone(1), sessions.journal(game).entries().getLast());
    }

    // The log tells when its entries were stored, as the rows keep it: a restore and an undo leave the times as they were,
    // and the rows from before the times have none.
    @Test
    void theLogsTimesComeFromTheRows() {
        val inMemory = ScriptedTurns.start();
        val start = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        sessions.start(game, ScriptedTurns.start());
        assertInstanceOf(Accepted.class, send(ScriptedTurns.inputs().getFirst().apply(inMemory.view())));
        assertInstanceOf(Accepted.class, sessions.undo(game, Viewer.player(1), host, sessions.status(game, Viewer.observer()).token()));
        val live = logTimes();

        assertFalse(live.isEmpty());
        assertTrue(live.stream().allMatch(at -> at != null && !at.isBefore(start) && !at.isAfter(Instant.now())), live.toString());
        sessions.evict(game);
        assertEquals(live, logTimes());

        jdbc.sql("UPDATE journal_entry SET recorded_at = NULL WHERE game_bundle_id = :game").param("game", game).update();
        sessions.evict(game);
        assertTrue(logTimes().stream().allMatch(Objects::isNull));
    }

    @Test
    void aGameRestoredFromTheRowsBeforeEveryCommandPlaysLikeOneInMemory() {
        val inMemory = ScriptedTurns.start();
        sessions.start(game, ScriptedTurns.start());
        assertSameGame(inMemory);

        for (val next : ScriptedTurns.inputs()) {
            sessions.evict(game);
            val input = next.apply(inMemory.view());
            input.applyTo(inMemory);

            assertInstanceOf(Accepted.class, send(input));
            assertSameGame(inMemory);
        }
        sessions.evict(game);
        assertEquals(GameSnapshot.of((Game) inMemory.view()), snapshot());
        val bundle = bundles.find(game).orElseThrow();
        assertEquals(List.of(GameStatus.RUNNING, 5), List.of(bundle.status(), bundle.turn()));
        assertEquals(inMemory.pendingInput().orElseThrow().players(), bundle.waitingForPlayerNumbers());
    }

    @Test
    void ofTwoAnswersToTheSameInputOneIsStale() throws Exception {
        val inMemory = ScriptedTurns.start();
        sessions.start(game, ScriptedTurns.start());
        val input = ScriptedTurns.inputs().getFirst().apply(inMemory.view());
        val token = sessions.status(game, Viewer.player(input.player())).token();
        val json = codec.writeEvent(input.submit());

        val start = new CountDownLatch(1);
        val results = new ArrayList<CommandResult>();
        try (val threads = Executors.newFixedThreadPool(2)) {
            val futures = List.of(
                    threads.submit(() -> {
                        start.await();
                        return sessions.submit(game, Viewer.player(input.player()), token, json);
                    }),
                    threads.submit(() -> {
                        start.await();
                        return sessions.submit(game, Viewer.player(input.player()), token, json);
                    }));
            start.countDown();
            for (val future : futures) {
                results.add(future.get());
            }
        }

        assertEquals(1, results.stream().filter(Accepted.class::isInstance).count(), results.toString());
        val stale = (Rejected) results.stream().filter(Rejected.class::isInstance).findFirst().orElseThrow();
        assertEquals(Reason.STALE, stale.reason());
        assertNotNull(stale.game());
    }

    @Test
    void aFailedAppendEvictsTheSessionAndTheNextCommandSeesTheStoredGame() {
        val inMemory = ScriptedTurns.start();
        sessions.start(game, ScriptedTurns.start());
        val before = snapshot();
        val sequence = rows();
        // a second writer was faster
        jdbc.sql("INSERT INTO journal_entry (game_bundle_id, sequence, entry) VALUES (:game, :sequence, '{}'::jsonb)")
                .param("game", game)
                .param("sequence", sequence + 1)
                .update();
        val input = ScriptedTurns.inputs().getFirst().apply(inMemory.view());

        val result = (Rejected) send(input);

        assertEquals(Reason.FAILURE, result.reason());
        assertTrue(sessions.cached(game).isEmpty());
        jdbc.sql("DELETE FROM journal_entry WHERE game_bundle_id = :game AND sequence > :sequence")
                .param("game", game)
                .param("sequence", sequence)
                .update();
        assertEquals(before, snapshot());
        assertInstanceOf(Accepted.class, send(input));
    }

    @Test
    void anInputThatFailsInTheEngineRollsBackAndWritesNothing() {
        val failing = single(new FailingEvent());
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1),
                new ScriptEvent(all(one(single(new NoOpEvent(1)), failing), single(new CylonsWinEvent())))));
        val session = sessions.cached(game).orElseThrow();
        val sequence = rows();
        val choose = (Choose) sessions.status(game, Viewer.player(1)).game().input();

        val result = (Rejected) sessions.choose(game, Viewer.player(1), sessions.status(game, Viewer.player(1)).token(),
                choose.options().indexOf(failing));

        assertEquals(Reason.FAILURE, result.reason());
        assertEquals(sequence, rows());
        assertSame(session, sessions.cached(game).orElseThrow());
        assertEquals(sequence, session.sequence());
    }

    @Test
    void anAnytimeEventRunsAheadOfAnotherPlayersInput() {
        val choice = one(single(new NoOpEvent(1)), single(new CylonsWinEvent()));
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1),
                new ScriptEvent(all(choice, single(new CylonsWinEvent())))));
        val sequence = rows();
        val json = (tools.jackson.databind.node.ObjectNode) codec.writeEvent(new AnytimeTestEvent(3));

        val accepted = sessions.submit(game, Viewer.player(2), sessions.status(game, Viewer.player(2)).token(), json);

        assertInstanceOf(Accepted.class, accepted);
        assertTrue(rows() > sequence);
        sessions.evict(game);
        assertFalse(liveGame().player(2).hasMiracleToken());
        assertTrue(liveGame().player(3).hasMiracleToken());
        assertInstanceOf(Choose.class, sessions.status(game, Viewer.player(1)).game().input());
        // he has no miracle token left to spend
        val again = sessions.submit(game, Viewer.player(2), sessions.status(game, Viewer.player(2)).token(), json);
        assertEquals(Reason.INVALID, ((Rejected) again).reason());
    }

    // Player 3's answer is secret, so player 2 was sent nothing since he was asked: the token he has still names what he
    // answers. Player 3's token from before he was asked doesn't.
    @Test
    void thePlayersOfASetAnswerWithTheTokensTheyWereAskedWith() {
        val set = new SimultaneousDecisionsEvent(List.of(
                new PlayerDecisionEvent<>(2, SecretTestEvent.class), new PlayerDecisionEvent<>(3, SecretTestEvent.class)));
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1), new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(set), single(new CylonsWinEvent())))));
        val beforeTheSet = sessions.status(game, Viewer.player(3)).token();
        assertFalse(waitingInSecret());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1),
                sessions.status(game, Viewer.player(1)).token(), codec.writeEvent(new NoOpEvent(1))));
        val second = sessions.status(game, Viewer.player(2)).token();
        assertEquals(List.of(2, 3), bundles.find(game).orElseThrow().waitingForPlayerNumbers());
        assertTrue(waitingInSecret());

        val stale = (Rejected) sessions.submit(game, Viewer.player(3), beforeTheSet,
                codec.writeEvent(new SecretTestEvent(3, false)));
        assertEquals(Reason.STALE, stale.reason());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(3), stale.game().token(),
                codec.writeEvent(new SecretTestEvent(3, false))));
        assertEquals(List.of(2), bundles.find(game).orElseThrow().waitingForPlayerNumbers());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), second,
                codec.writeEvent(new SecretTestEvent(2, true))));

        assertFalse(liveGame().player(2).hasMiracleToken());
        assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
    }

    // Without the option "Wait for interrupt cards" player 3's card closes the window, so player 2's, which crossed it,
    // comes too late and stays in his hand.
    @Test
    void theFirstInterruptCardTurnsDownTheOneThatCrossedIt() {
        val second = new SkillCard(3, SkillCardType.STRATEGIC_PLANNING);
        val third = new SkillCard(4, SkillCardType.STRATEGIC_PLANNING);
        sessions.start(game, TestEngines.start(3, Randomness.seeded(42), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, Character.WILLIAM_ADAMA), new SelectCharacterEvent(2, Character.LAURA_ROSLIN),
                        new SelectCharacterEvent(3, Character.KARA_STARBUCK_THRACE)),
                all(new GiveSkillCardEvent(2, second), new GiveSkillCardEvent(3, third)),
                single(new KeepTabsOnVisitorFailEvent()),
                one(new NoOpEvent(1), new CylonsWinEvent())))).takeOnlyAnswers());
        assertEquals(List.of(2, 3), bundles.find(game).orElseThrow().waitingForPlayerNumbers());
        val asked = token(2);

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(3), token(3),
                codec.writeEvent(PlayInterruptCardEvent.play(3, third))));
        assertEquals(List.of(1), bundles.find(game).orElseThrow().waitingForPlayerNumbers());
        val late = sessions.submit(game, Viewer.player(2), asked, codec.writeEvent(PlayInterruptCardEvent.play(2, second)));

        assertEquals(Reason.STALE, ((Rejected) late).reason());
        assertEquals(List.of(second), liveGame().player(2).skillCards().cards());
        assertEquals(List.of(SkillCardType.STRATEGIC_PLANNING), liveGame().turn().dieRoll().cards());
    }

    // Player 2's pick shows player 3 a new game, but his own crossed it: he is still asked the same.
    @Test
    void thePlayersOfAnOpenSetAnswerWithTheTokensTheyWereAskedWithToo() {
        val set = new SimultaneousDecisionsEvent(List.of(
                new PlayerDecisionEvent<>(2, PickDrawEvent.class, EventConstraint.MAY_DRAW_2),
                new PlayerDecisionEvent<>(3, PickDrawEvent.class, EventConstraint.MAY_DRAW_2)));
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, Character.WILLIAM_ADAMA), new SelectCharacterEvent(2, Character.LAURA_ROSLIN),
                        new SelectCharacterEvent(3, Character.KARA_STARBUCK_THRACE)),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(set), single(set),
                single(new CylonsWinEvent())))));
        val beforeTheSet = token(3);
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1), token(1), codec.writeEvent(new NoOpEvent(1))));
        assertFalse(waitingInSecret());
        val asked = token(3);
        val nothing = Map.<SkillCardColor, Integer>of();

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), token(2),
                codec.writeEvent(new PickDrawEvent(2, nothing, null))));
        assertNotEquals(asked, token(3));
        assertEquals(Reason.STALE, ((Rejected) sessions.submit(game, Viewer.player(3), beforeTheSet,
                codec.writeEvent(new PickDrawEvent(3, nothing, null)))).reason());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(3), asked,
                codec.writeEvent(new PickDrawEvent(3, nothing, null))));

        // the next set asks him anew
        assertEquals(List.of(2, 3), bundles.find(game).orElseThrow().waitingForPlayerNumbers());
        assertEquals(Reason.STALE, ((Rejected) sessions.submit(game, Viewer.player(3), asked,
                codec.writeEvent(new PickDrawEvent(3, nothing, null)))).reason());
    }

    // The pause goes on: the game he was asked with stays, and he answers with the token the log's line came with.
    @Test
    void theHostRevealsWhomASecretPauseWaitsForAndNobodyElseDoes() {
        val other = createUser("other");
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1), new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(new PlayerDecisionEvent<>(2, SecretTestEvent.class)),
                single(new CylonsWinEvent())))));
        val open = (Rejected) sessions.revealWaitedFor(game, Viewer.player(1), host, sessions.status(game, Viewer.player(1)).token());
        assertEquals(Reason.INVALID, open.reason());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1),
                sessions.status(game, Viewer.player(1)).token(), codec.writeEvent(new NoOpEvent(1))));
        val asked = sessions.status(game, Viewer.player(2));

        val refused = (Rejected) sessions.revealWaitedFor(game, Viewer.player(2), other, asked.token());
        assertEquals(Reason.INVALID, refused.reason());
        for (int reveal = 0; reveal < 2; reveal++) {
            assertInstanceOf(Accepted.class, sessions.revealWaitedFor(game, Viewer.player(1), host,
                    sessions.status(game, Viewer.player(1)).token()));
        }

        sessions.evict(game);
        assertEquals(new WaitRevealed(1, List.of(2)), sessions.journal(game).entries().getLast());
        assertInstanceOf(WaitRevealedLog.class, sessions.history(game, Viewer.observer()).log().entries().getLast());
        assertEquals(asked.game(), sessions.status(game, Viewer.player(2)).game());
        assertInstanceOf(Waiting.class, sessions.status(game, Viewer.player(3)).game().input());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2),
                sessions.status(game, Viewer.player(2)).token(), codec.writeEvent(new SecretTestEvent(2, false))));
    }

    // The room shows the game's status and winner, so the table hears of the ending.
    @Test
    void anEndingChangesTheRoom() {
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1), new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)), single(new CylonsWinEvent())))));
        assertEquals(0, events.stream(RoomChanged.class).count());

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1),
                sessions.status(game, Viewer.player(1)).token(), codec.writeEvent(new NoOpEvent(1))));

        assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
        assertEquals(List.of(new RoomChanged(game)), events.stream(RoomChanged.class).toList());
    }

    // What a player was told holds while the game waits for him: his own move ends it, an answer, a choice or an anytime
    // event, though he is asked again. A setting is no move, nor is a refused answer, and whoever takes a seat was told
    // nothing.
    @Test
    void aPlayerIsToldOncePerWait() {
        val second = createUser("second");
        participants.add(game, host, 1);
        participants.add(game, second, 2);
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1), new ScriptEvent(all(
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class)),
                one(single(new NoOpEvent(1)), single(new CylonsWinEvent())),
                single(new PlayerDecisionEvent<>(1, NoOpEvent.class))))));
        tellEveryone();

        assertInstanceOf(Rejected.class, sessions.submit(game, Viewer.player(2), token(2), codec.writeEvent(new NoOpEvent(2))));
        assertEquals(List.of(1, 2), told());
        assertInstanceOf(Accepted.class, sessions.changePassModes(game, Viewer.player(1), PassModes.RECOMMENDED));
        assertEquals(List.of(1), told());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1), token(1), codec.writeEvent(new NoOpEvent(1))));
        assertEquals(List.of(), told());

        tellEveryone();
        assertInstanceOf(Accepted.class, sessions.choose(game, Viewer.player(1), token(1), 0));
        assertEquals(List.of(), told());

        tellEveryone();
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(2), token(2),
                codec.writeEvent(new AnytimeTestEvent(2))));
        assertEquals(List.of(1), told());
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(1), token(1),
                codec.writeEvent(new AnytimeTestEvent(1))));
        assertEquals(List.of(), told());

        tellEveryone();
        participants.seat(game, second, null);
        participants.seat(game, second, 2);
        assertEquals(List.of(1), told());
    }

    private void tellEveryone() {
        jdbc.sql("UPDATE participant SET notified_to_move = true, notified_ahead = true WHERE game_bundle_id = :game")
                .param("game", game).update();
    }

    private List<Integer> told() {
        return jdbc.sql("""
                        SELECT player_number FROM participant
                        WHERE game_bundle_id = :game AND (notified_to_move OR notified_ahead) ORDER BY player_number""")
                .param("game", game).query(Integer.class).list();
    }

    private String token(int player) {
        return sessions.status(game, Viewer.player(player)).token();
    }

    // The table's game clock runs from the start to the ending.
    @Test
    void theGameIsTimedFromItsStartToItsEnding() {
        startAGameThatEndsOnTheSecondOption();
        val started = bundles.find(game).orElseThrow();
        assertNotNull(started.startedAt());
        assertNull(started.endedAt());

        assertInstanceOf(Accepted.class, sessions.choose(game, Viewer.player(1),
                sessions.status(game, Viewer.player(1)).token(), 1));

        val ended = bundles.find(game).orElseThrow();
        assertEquals(started.startedAt(), ended.startedAt());
        assertNotNull(ended.endedAt());
        assertFalse(ended.endedAt().isBefore(ended.startedAt()));
    }

    // Not even the host's undo or a sandbox's goes back past the ending, and an abandon that comes after it (a vote passes
    // before the game's lock is taken) leaves the game as it ended.
    @Test
    void aFinishedGameTakesNoCommand() {
        startAGameThatEndsOnTheSecondOption();
        assertInstanceOf(Accepted.class, sessions.choose(game, Viewer.player(1),
                sessions.status(game, Viewer.player(1)).token(), 1));
        val ended = bundles.find(game).orElseThrow();
        val rows = rows();
        val token = sessions.status(game, Viewer.player(1)).token();

        for (val result : List.of(
                sessions.undo(game, Viewer.player(1), host, token),
                sessions.undo(game, Viewer.sandbox(), null, token),
                sessions.submit(game, Viewer.player(2), token, codec.writeEvent(new AnytimeTestEvent(3))),
                sessions.choose(game, Viewer.player(1), token, 0))) {
            val rejected = (Rejected) result;
            assertEquals(Reason.INVALID, rejected.reason());
            assertEquals(GameSessions.GAME_OVER, rejected.message());
        }
        sessions.abandon(game);

        assertEquals(rows, rows());
        assertEquals(ended, bundles.find(game).orElseThrow());
        assertNotNull(sessions.status(game, Viewer.player(1)).game().outcome());
    }

    private void startAGameThatEndsOnTheSecondOption() {
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1),
                new ScriptEvent(one(single(new NoOpEvent(1)), single(new CylonsWinEvent())))));
    }

    // A sandbox answers whoever is asked, a set's players in its order.
    @Test
    void aSandboxAnswersASetInItsOrder() {
        val set = new SimultaneousDecisionsEvent(List.of(
                new PlayerDecisionEvent<>(3, SecretTestEvent.class), new PlayerDecisionEvent<>(2, SecretTestEvent.class)));
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1),
                new ScriptEvent(all(single(set), single(new CylonsWinEvent())))));
        val status = sessions.status(game, Viewer.sandbox());
        assertEquals(3, ((Decide) status.game().input()).player());

        val accepted = sessions.submit(game, Viewer.sandbox(), status.token(), codec.writeEvent(new SecretTestEvent(3, true)));

        assertInstanceOf(Accepted.class, accepted);
        assertEquals(2, ((Decide) sessions.status(game, Viewer.sandbox()).game().input()).player());
    }

    @Test
    void aSandboxSubmitsAnAnytimeEventForThePlayerItNames() {
        sessions.start(game, TestEngines.start(3, Randomness.seeded(1),
                new ScriptEvent(all(one(single(new NoOpEvent(1)), single(new CylonsWinEvent())), single(new CylonsWinEvent())))));
        val token = sessions.status(game, Viewer.sandbox()).token();

        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.sandbox(), token, codec.writeEvent(new AnytimeTestEvent(3))));

        assertFalse(liveGame().player(3).hasMiracleToken());
        assertTrue(liveGame().player(1).hasMiracleToken());
    }

    @Test
    void aGameOfAnotherFormatVersionIsNotOpened() {
        val old = bundles.create("old", createUser("host"));
        bundles.updateSummary(old, GameStatus.RUNNING, 3, null, List.of(1), false);
        bundles.formatVersion(old, JournalCodec.FORMAT_VERSION + 1);
        // started without a format, by a version from before V15 during the rollback of a failed deploy
        val unknown = bundles.create("unknown", createUser("host"));
        bundles.updateSummary(unknown, GameStatus.RUNNING, 3, null, List.of(1), false);

        val failure = assertThrows(GameNotAvailableException.class, () -> sessions.status(old, Viewer.observer()));

        assertTrue(failure.getMessage().contains("another version"), failure.getMessage());
        assertThrows(GameNotAvailableException.class, () -> sessions.status(unknown, Viewer.observer()));
    }

    @Test
    void anObserverCantPlayAndADecisionTakesOnlyItsType() {
        val inMemory = ScriptedTurns.start();
        sessions.start(game, ScriptedTurns.start());
        val input = ScriptedTurns.inputs().getFirst().apply(inMemory.view());
        val token = sessions.status(game, Viewer.observer()).token();

        assertEquals(Reason.INVALID, ((Rejected) sessions.submit(game, Viewer.observer(), token,
                codec.writeEvent(input.submit()))).reason());
        assertEquals(Reason.INVALID, ((Rejected) sessions.submit(game, Viewer.player(input.player()), token,
                codec.writeEvent(new NoOpEvent(input.player())))).reason());
        // the player number comes from the connection, not from the client
        val json = (tools.jackson.databind.node.ObjectNode) codec.writeEvent(input.submit());
        json.put("playerNumber", input.player() % 3 + 1);
        assertInstanceOf(Accepted.class, sessions.submit(game, Viewer.player(input.player()), token, json));
    }

    private CommandResult send(ScriptedTurns.Input input) {
        val viewer = Viewer.player(input.player());
        val status = sessions.status(game, viewer);
        if (input.submit() != null) {
            return sessions.submit(game, viewer, status.token(), codec.writeEvent(input.submit()));
        }
        val options = ((Choose) status.game().input()).options();
        return sessions.choose(game, viewer, status.token(), options.indexOf(input.choose()));
    }

    private void assertSameGame(GameEngine inMemory) {
        val expected = GameSnapshot.of((Game) inMemory.view()).values();
        val actual = snapshot().values();
        val differing = expected.keySet().stream()
                .filter(key -> !java.util.Objects.equals(expected.get(key), actual.get(key)))
                .map(key -> key + ": " + expected.get(key) + " != " + actual.get(key))
                .toList();
        assertEquals(List.of(), differing);
    }

    private Game liveGame() {
        sessions.status(game, Viewer.observer()); // loads the session
        return (Game) sessions.cached(game).orElseThrow().view();
    }

    private GameSnapshot snapshot() {
        sessions.status(game, Viewer.observer()); // loads the session
        return GameSnapshot.of((Game) sessions.cached(game).orElseThrow().view());
    }

    private List<Instant> logTimes() {
        return sessions.history(game, Viewer.observer()).log().entries().stream()
                .filter(ScopeLog.class::isInstance)
                .map(ScopeLog.class::cast)
                .map(ScopeLog::at)
                .toList();
    }

    private boolean waitingInSecret() {
        return jdbc.sql("SELECT waiting_in_secret FROM game_bundle WHERE id = :game")
                .param("game", game)
                .query(Boolean.class)
                .single();
    }

    private int rows() {
        return jdbc.sql("SELECT count(*) FROM journal_entry WHERE game_bundle_id = :game")
                .param("game", game)
                .query(Integer.class)
                .single();
    }
}
