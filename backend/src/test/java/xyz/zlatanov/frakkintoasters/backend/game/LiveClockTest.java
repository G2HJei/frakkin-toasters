package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore;
import xyz.zlatanov.frakkintoasters.backend.bot.BotUsers;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.chat.ChatMessages;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat.SeatChange;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.history.SiteHistory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.GameLimit;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby.Role;
import xyz.zlatanov.frakkintoasters.backend.lobby.OnlineUsers;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.backend.lobby.Presence;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.LeaveReason;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats.VoteKind;
import xyz.zlatanov.frakkintoasters.backend.lobby.TimeOuts;
import xyz.zlatanov.frakkintoasters.backend.problem.ProblemReports;
import xyz.zlatanov.frakkintoasters.backend.profile.ProfileStore;
import xyz.zlatanov.frakkintoasters.backend.statistics.StatisticsStore;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns.Input;
import xyz.zlatanov.frakkintoasters.engine.SecretTestEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.TimeAdded;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Randomness;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SAUL_TIGH;

/**
 * A live game of 30 minutes per player, with a clock the test moves. The sessions and the lobby are the test's own, as
 * the application's keep the real time, and nothing they announce reaches it: its bots would answer from its sessions.
 */
class LiveClockTest extends BackendTest {

    private static final Followup PLAYER_1         = single(new PlayerDecisionEvent<>(1, NoOpEvent.class));
    private static final Followup PLAYER_2         = single(new PlayerDecisionEvent<>(2, NoOpEvent.class));
    private static final Followup PLAYER_2_SECRET  = single(new PlayerDecisionEvent<>(2, SecretTestEvent.class));
    // an undo stops only where there is more than one answer
    private static final Followup PLAYER_1_SELECTS = single(new PlayerDecisionEvent<>(1, SelectCharacterEvent.class));
    private static final Followup PLAYER_2_SELECTS = single(new PlayerDecisionEvent<>(2, SelectCharacterEvent.class));
    private static final Followup CYLONS_WIN       = single(new CylonsWinEvent());

    @Autowired
    GameBundles         bundles;
    @Autowired
    SeatResults         results;
    @Autowired
    ResponseTimes       responseTimes;
    @Autowired
    StatisticsStore     statistics;
    @Autowired
    ProblemReports      problems;
    @Autowired
    JournalStore        store;
    @Autowired
    ChatMessages        messages;
    @Autowired
    PassSettings        settings;
    @Autowired
    MoveNotices         notices;
    @Autowired
    JournalCodec        codec;
    @Autowired
    StateTokens         tokens;
    @Autowired
    RandomnessSource    randomness;
    @Autowired
    TransactionTemplate transaction;
    @Autowired
    BotUsers            botUsers;
    @Autowired
    Participants        participants;
    @Autowired
    Seats               seats;
    @Autowired
    GameLimit           limit;
    @Autowired
    OnlineUsers         onlineUsers;
    @Autowired
    SiteHistory         history;
    @Autowired
    AchievementStore    achievements;
    @Autowired
    ProfileStore        profiles;
    @Autowired
    Chat                chat;

    private final TestClock       time  = new TestClock();
    private final List<SeatClock> sent  = new ArrayList<>();
    private final List<UUID>      users = new ArrayList<>();
    private       GameSessions    sessions;
    private       Lobby           lobby;
    private       UUID            game;

    @BeforeEach
    void startTheServer() {
        val beans = new StaticListableBeanFactory();
        beans.addBean("sink", new ProjectionSink() {
            @Override
            public void publish(UUID gameBundleId, Publication publication) {
            }

            @Override
            public void clock(UUID gameBundleId, SeatClock clock) {
                sent.add(clock);
            }
        });
        val sinks = beans.getBeanProvider(ProjectionSink.class);
        sessions = new GameSessions(bundles, results, responseTimes, statistics, achievements, problems, store, messages, settings, notices,
                codec, tokens, randomness, transaction, sinks, event -> {
        }, false, true, time);
        lobby = new Lobby(bundles, botUsers, participants, seats, limit, new Presence(sinks, event -> {
        }, participants), onlineUsers, sessions, history, achievements, profiles, chat, transaction, jdbc, event -> {
        });
    }

    @Test
    void onlyWhoeverTheGameAsksPaysForTheWait() {
        start(3, all(PLAYER_1, PLAYER_2_SECRET, PLAYER_2, CYLONS_WIN));
        assertMinutes(30, 30, 30);

        time.pass(5);
        submit(1, new NoOpEvent(1));
        assertMinutes(25, 30, 30);

        time.pass(2);
        assertMinutes(25, 28, 30);
        assertEquals(minutes(23, 28, 28), clock().seenBy(Viewer.observer()));
        assertEquals(minutes(25, 28, 28), clock().seenBy(Viewer.player(1)));

        submit(2, new SecretTestEvent(2, false));
        time.pass(1);
        submit(2, new NoOpEvent(2));
        time.pass(60);
        assertMinutes(25, 27, 30); // the game is over
        assertEquals(minutes(25, 27, 30), bundles.find(game).orElseThrow().timeLeft());
    }

    // The set-up ends with the start of turn 1, and the rest of the game's turns come one by one.
    @Test
    void theOthersTimesAreSetAtEachNewTurnAndSentThen() {
        start(3, ScriptedTurns.start());
        val inputs = ScriptedTurns.inputs();
        val inMemory = ScriptedTurns.start();

        var asked = 0;
        for (val next : inputs) {
            val input = next.apply(inMemory.view());
            val turn = inMemory.view().turn().number();
            asked += inMemory.pendingInput().orElseThrow().players().size();
            val already = sent.size();
            input.applyTo(inMemory);
            time.advance(Duration.ofSeconds(7));

            answer(input);

            val newTurn = inMemory.view().turn().number() > turn;
            assertEquals(already + (newTurn ? 1 : 0), sent.size());
            if (newTurn) {
                val clock = sent.getLast();
                for (int seat = 0; seat < 3; seat++) {
                    val gap = clock.shown().get(seat) - clock.left().get(seat);
                    assertTrue(gap >= 0 && gap < 60_000, "rounded up to the minute: " + clock);
                    assertEquals(0, clock.shown().get(seat) % 60_000);
                }
            }
        }

        assertEquals(5, sent.size());
        val lost = 3 * 30 * 60_000 - clock().left().stream().mapToLong(Long::longValue).sum();
        assertTrue(asked > inputs.size(), "the starting hands are picked at once");
        assertEquals(asked * 7_000L, lost, "each second is paid by everyone the game waited for");
    }

    @Test
    void aRestartCostsNobodyAndIsNoMove() {
        start(3, all(PLAYER_1, PLAYER_2, CYLONS_WIN));
        time.pass(5);
        jdbc.sql("UPDATE game_bundle SET updated_at = updated_at - INTERVAL '1 hour' WHERE id = :game").param("game", game).update();
        val moved = bundles.find(game).orElseThrow().updatedAt();

        sessions.stopping();
        assertEquals(minutes(25, 30, 30), bundles.find(game).orElseThrow().timeLeft());
        time.pass(600);
        startTheServer();
        sessions.loadLiveGames();

        assertEquals(moved, bundles.find(game).orElseThrow().updatedAt());
        assertTrue(sessions.cached(game).isPresent(), "the game nobody opened runs on");
        assertMinutes(25, 30, 30);
        time.pass(3);
        assertMinutes(22, 30, 30);
    }

    @Test
    void anUndoGivesNoTimeBack() {
        start(3, all(PLAYER_1_SELECTS, PLAYER_2, CYLONS_WIN));
        time.pass(5);
        submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        time.pass(4);

        assertAccepted(sessions.undo(game, Viewer.player(1), users.getFirst(), token(1)));

        assertMinutes(25, 26, 30);
        time.pass(1);
        assertMinutes(24, 26, 30);
    }

    // The sweep comes once a minute: what the player sends before it comes too late already.
    @Test
    void aPlayerOutOfTimeAnswersNothingMoreThoughHisSeatIsStillHis() {
        start(3, all(PLAYER_2_SECRET, CYLONS_WIN));
        time.pass(31);

        assertEquals(GameSessions.OUT_OF_TIME, refusal(sessions.submit(game, Viewer.player(2), token(2),
                codec.writeEvent(new SecretTestEvent(2, false)))));
        assertEquals(GameSessions.OUT_OF_TIME, refusal(sessions.changePassModes(game, Viewer.player(2), PassModes.RECOMMENDED)));
        assertAccepted(sessions.changePassModes(game, Viewer.player(1), PassModes.RECOMMENDED));

        val room = lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0);
        sweep();

        assertEquals(List.of(), room.outOfTime());
        assertEquals(List.of(), lobby.room(game).vacantSeats(), "the added time saved his seat");
        assertMinutes(60, 30, 60);
        submit(2, new SecretTestEvent(2, false));
        assertEquals(GameStatus.FINISHED, bundles.find(game).orElseThrow().status());
    }

    @Test
    void whoeverRunsOutOfTimeLosesHisSeatToABotAlone() {
        start(4, all(PLAYER_2, PLAYER_2, CYLONS_WIN));
        val dualla = createUser("Dualla");
        lobby.join(game, dualla, Role.OBSERVER);
        time.pass(29);
        sweep();
        assertEquals(List.of(), lobby.room(game).vacantSeats());
        time.pass(1);

        sweep();

        val room = lobby.room(game);
        assertEquals(List.of(2), room.vacantSeats());
        assertEquals(List.of(2), room.outOfTime());
        assertEquals(GameStatus.RUNNING, room.status());
        assertEquals(LeaveReason.TIMED_OUT, room.seatHistory().stream()
                .filter(holder -> holder.userId().equals(users.get(1))).findFirst().orElseThrow().reason());
        val told = chat.history(game).messages().getLast();
        assertEquals(List.of(users.get(1).toString(), 2, SeatChange.TIMED_OUT),
                List.of(told.userId(), told.playerNumber(), told.seatChange()));
        assertRefused(() -> lobby.takeSeat(game, dualla, 2));
        assertRefused(() -> lobby.takeSeat(game, users.get(1), 2));

        lobby.addBot(game, users.getFirst(), BotPreset.STEADY, 2);
        assertEquals(List.of(), lobby.room(game).outOfTime());
        time.pass(10);
        sweep();
        assertEquals(List.of(), lobby.room(game).vacantSeats(), "a bot needs no time");
        submit(2, new NoOpEvent(2));

        lobby.removeBot(game, users.getFirst(), 2);
        assertRefused(() -> lobby.takeSeat(game, users.get(1), 2));
        val more = lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0);
        assertEquals(List.of(), more.outOfTime());
        time.pass(10); // the seat is vacant
        lobby.takeSeat(game, users.get(1), 2);
        assertMinutes(60, 30, 60, 60);
        time.pass(4);
        assertMinutes(60, 26, 60, 60);
    }

    @Test
    void theLastPersonOutOfTimeAbandonsTheGame() {
        start(3, all(PLAYER_2, CYLONS_WIN));
        lobby.leave(game, users.getFirst());
        lobby.leave(game, users.getLast());
        time.pass(30);

        sweep();

        assertTrue(bundles.find(game).isEmpty());
        assertEquals(List.of(), sessions.outOfTime().getOrDefault(game, List.of()));
    }

    @Test
    void theClockStandsWhileNobodyHoldsTheSeat() {
        start(4, all(PLAYER_2, CYLONS_WIN));
        time.pass(5);

        lobby.kick(game, users.getFirst(), users.get(1), false);

        time.pass(50);
        assertMinutes(30, 25, 30, 30);
        val dualla = createUser("Dualla");
        lobby.join(game, dualla, Role.OBSERVER);
        lobby.takeSeat(game, dualla, 2);
        time.pass(5);
        assertMinutes(30, 20, 30, 30);
    }

    // The host's vote passes alone, so the players of his game vote without him.
    @Test
    void moreThanHalfOfThePlayersGiveEveryoneMoreTime() {
        start(3, all(PLAYER_1, PLAYER_2, CYLONS_WIN));
        time.pass(5);

        val open = lobby.vote(game, users.get(1), VoteKind.EXTRA_TIME, 0);
        assertEquals(List.of(new Lobby.Vote(VoteKind.EXTRA_TIME, 0, List.of(users.get(1)), 2)), open.votes());
        assertMinutes(25, 30, 30);
        assertEquals(List.of(), sent);

        val passed = lobby.vote(game, users.get(2), VoteKind.EXTRA_TIME, 0);

        assertEquals(List.of(), passed.votes());
        assertMinutes(55, 60, 60);
        assertEquals(List.of(new TimeAdded(null, true, 30)), added());
        assertEquals(1, sent.size());

        lobby.vote(game, users.get(1), VoteKind.EXTRA_TIME, 0);
        assertEquals(List.of(), lobby.withdraw(game, users.get(1), VoteKind.EXTRA_TIME, 0).votes());
        lobby.vote(game, users.get(1), VoteKind.EXTRA_TIME, 0);
        lobby.vote(game, users.get(2), VoteKind.EXTRA_TIME, 0);
        assertMinutes(85, 90, 90);
    }

    @Test
    void theHostAddsTimeAtOnceSeatedOrNot() {
        start(4, all(PLAYER_2, CYLONS_WIN));
        lobby.vote(game, users.get(2), VoteKind.EXTRA_TIME, 0);

        val room = lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0);

        assertEquals(List.of(), room.votes(), "the players' open vote is settled with it");
        assertMinutes(60, 60, 60, 60);
        lobby.leave(game, users.getFirst());
        lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0);
        assertMinutes(90, 90, 90, 90);
        assertEquals(List.of(new TimeAdded(1, false, 30), new TimeAdded(null, false, 30)), added());
    }

    // Three of four need to vote, and two of three.
    @Test
    void anOpenVoteIsCountedAgainAsASeatEmpties() {
        for (val change : List.<Runnable>of(
                () -> lobby.leave(game, users.getFirst()),
                () -> lobby.kick(game, users.getFirst(), users.get(3), false),
                () -> lobby.vote(game, users.getFirst(), VoteKind.VACATE, 4),
                () -> {
                    time.pass(30);
                    sweep();
                })) {
            users.clear();
            start(4, all(single(new PlayerDecisionEvent<>(4, NoOpEvent.class)), CYLONS_WIN));
            lobby.vote(game, users.get(1), VoteKind.EXTRA_TIME, 0);
            lobby.vote(game, users.get(2), VoteKind.EXTRA_TIME, 0);
            assertEquals(List.of(), added());

            change.run();

            assertEquals(List.of(new TimeAdded(null, true, 30)), added());
            assertEquals(List.of(), lobby.room(game).votes());
        }
    }

    // The line and the time outlive a restart, and an undo of the moves before them.
    @Test
    void addedTimeStays() {
        start(3, all(PLAYER_1_SELECTS, PLAYER_2_SELECTS, PLAYER_1, CYLONS_WIN));
        submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        time.pass(5);
        lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0);
        submit(2, new SelectCharacterEvent(2, LAURA_ROSLIN));
        lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0);
        assertMinutes(90, 85, 90);
        val entries = sessions.journal(game).entries();

        sessions.stopping();
        startTheServer();

        assertEquals(entries, sessions.journal(game).entries());
        assertMinutes(90, 85, 90);

        for (int undo = 0; undo < 2; undo++) {
            assertAccepted(sessions.undo(game, Viewer.player(1), users.getFirst(), token(1)));
            assertEquals(List.of(new TimeAdded(1, false, 30), new TimeAdded(1, false, 30)), added());
            assertMinutes(90, 85, 90);
        }
        val undone = sessions.journal(game).entries();
        sessions.stopping();
        startTheServer();
        assertEquals(undone, sessions.journal(game).entries());
        assertMinutes(90, 85, 90);
    }

    @Test
    void aPbemGameHasNoClock() {
        start(3, GameBundle.Pace.PBEM, engine(3, all(PLAYER_1, PLAYER_2, CYLONS_WIN)));
        time.pass(10_000);

        sweep();
        sessions.clock(game, clock -> fail("A PBEM game has no clock"));
        assertRefused(() -> lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0));
        assertEquals("Only a live game has a clock", refusal(sessions.addTime(game, 1, false)));
        submit(1, new NoOpEvent(1));

        assertEquals(List.of(), sent);
        assertEquals(List.of(), added());
        assertNull(bundles.find(game).orElseThrow().timeLeft());
        assertEquals(List.of(), lobby.room(game).vacantSeats());
    }

    @Test
    void aGameThatIsOverGetsNoMoreTime() {
        start(3, all(PLAYER_1, CYLONS_WIN));
        submit(1, new NoOpEvent(1));

        assertEquals(GameSessions.GAME_OVER, refusal(sessions.addTime(game, 1, false)));
        assertRefused(() -> lobby.vote(game, users.getFirst(), VoteKind.EXTRA_TIME, 0));
    }

    private void start(int players, Followup script) {
        start(players, engine(players, script));
    }

    private void start(int players, GameEngine engine) {
        start(players, GameBundle.Pace.LIVE, engine);
    }

    // what the lobby's start does, with the test's engine and everyone away
    private void start(int players, GameBundle.Pace pace, GameEngine engine) {
        IntStream.rangeClosed(1, players).forEach(seat -> users.add(createUser("Player " + seat)));
        game = lobby.host(users.getFirst(), "Live").id();
        users.subList(1, players).forEach(user -> lobby.join(game, user, Role.PLAYER));
        bundles.pace(game, pace, 30);
        for (int seat = 1; seat <= players; seat++) {
            seats.take(game, seat, users.get(seat - 1));
        }
        bundles.playerCount(game, players);
        sessions.start(game, engine);
    }

    private static GameEngine engine(int players, Followup script) {
        return TestEngines.start(players, Randomness.seeded(1), new ScriptEvent(script));
    }

    private void sweep() {
        new TimeOuts(sessions, lobby, true).sweep();
    }

    private void submit(int player, Event event) {
        assertAccepted(sessions.submit(game, Viewer.player(player), token(player), codec.writeEvent(event)));
    }

    private void answer(Input input) {
        if (input.submit() != null) {
            submit(input.player(), input.submit());
            return;
        }
        val asked = (AwaitingChoice) sessions.cached(game).orElseThrow().engine().pendingInput().orElseThrow();
        assertAccepted(sessions.choose(game, Viewer.player(input.player()), token(input.player()),
                List.copyOf(asked.options()).indexOf(input.choose())));
    }

    private String token(int player) {
        return sessions.status(game, Viewer.player(player)).token();
    }

    private SeatClock clock() {
        val clocks = new ArrayList<SeatClock>();
        sessions.clock(game, clocks::add);
        return clocks.getFirst();
    }

    private void assertMinutes(long... left) {
        assertEquals(minutes(left), clock().left());
    }

    private static List<Long> minutes(long... minutes) {
        return Arrays.stream(minutes).mapToObj(each -> each * 60_000).toList();
    }

    private List<TimeAdded> added() {
        return sessions.journal(game).entries().stream()
                .filter(TimeAdded.class::isInstance)
                .map(TimeAdded.class::cast)
                .toList();
    }

    private static void assertAccepted(CommandResult result) {
        assertInstanceOf(Accepted.class, result, result.toString());
    }

    private static String refusal(CommandResult result) {
        return assertInstanceOf(Rejected.class, result).message();
    }

    private static void assertRefused(Runnable call) {
        assertThrows(ResponseStatusException.class, call::run);
    }

    private static final class TestClock extends Clock {

        private Instant now = Instant.parse("2026-12-22T12:00:00Z");

        void pass(int minutes) {
            advance(Duration.ofMinutes(minutes));
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
