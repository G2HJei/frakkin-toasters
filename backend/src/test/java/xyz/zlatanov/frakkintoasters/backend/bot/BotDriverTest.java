package xyz.zlatanov.frakkintoasters.backend.bot;

import lombok.val;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Accepted;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Lobby;
import xyz.zlatanov.frakkintoasters.backend.lobby.Seats;
import xyz.zlatanov.frakkintoasters.backend.sandbox.Sandboxes;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink.GameMessage;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bots play through {@link GameSessions} beside a person, whom the test plays from his seat's projection as the table
 * would.
 */
class BotDriverTest extends BackendTest {

    private static final long        SEED      = 23L;
    private static final int         PERSON_SEAT = 1;
    private static final Viewer      PERSON    = Viewer.player(PERSON_SEAT);
    private static final Duration    GAME_TIME = Duration.ofMinutes(2);
    private static final List<Integer> BOTS    = List.of(2, 3, 4);

    @Autowired
    Lobby        lobby;
    @Autowired
    Seats        seats;
    @Autowired
    GameBundles  bundles;
    @Autowired
    GameSessions sessions;
    @Autowired
    JournalCodec codec;
    @Autowired
    BotDriver    driver;
    @Autowired
    Sandboxes    sandboxes;

    // The bots play on until the person is asked: the next test's bots would play in this game too.
    @AfterEach
    void standardBots() {
        driver.bots(preset -> Bot.standard());
        await(driver::idle, Instant.now().plus(GAME_TIME), "the bots to finish");
    }

    @Test
    void aPersonAndThreeBotsPlayAGameToItsEndAcrossAnEvictionARestartAndAnUndo() {
        val host = createUser("Adama");
        val game = gameWithBots(host);
        val before = driver.activity();
        val deadline = Instant.now().plus(GAME_TIME);
        val random = new Random(SEED);
        var answers = 0;
        var undone = false;
        var restarted = false;
        for (var asked = turn(game, deadline); asked.isPresent(); asked = turn(game, deadline)) {
            answers++;
            if (answers == 3) {
                assertMemoriesFoldAsFromTheStart(game, deadline);
            }
            if (answers == 5) {
                sessions.evict(game);
            }
            if (answers == 8 && !undone) {
                assertInstanceOf(Accepted.class, sessions.undo(game, PERSON, host, settledTurn(game, deadline).token()));
                undone = true;
                continue;
            }
            if (answers >= 10 && !restarted) {
                restarted = restart(game, random, deadline);
                continue;
            }
            val result = answer(game, asked.get(), random);
            if (result instanceof Rejected rejected && rejected.reason() == Reason.STALE) {
                continue; // a bot answered the same simultaneous decision first (answerNext)
            }
            assertInstanceOf(Accepted.class, result, result::toString);
        }

        val bundle = bundles.find(game).orElseThrow();
        assertEquals(GameStatus.FINISHED, bundle.status(), "the game ends");
        assertEquals(EndReason.WON, bundle.endReason());
        assertTrue(undone, "the host undid");
        assertTrue(restarted, "the server restarted while the game waited for a bot, in " + answers + " answers");
        assertEquals(before.refused(), driver.activity().refused(), "the game refused no bot's answer");
        assertTheBotsTalked(game);
    }

    // What an undo took back has no place any more, and may come again. At one point of the game nobody repeats himself,
    // also not after a restart, but for the cards he adds against the advice to save them.
    private void assertTheBotsTalked(UUID game) {
        val said = jdbc.sql("""
                        SELECT c.sequence || ' ' || c.player_number || ' ' || c.text
                        FROM chat_message c JOIN app_user u ON u.id = c.user_id
                        WHERE c.game_bundle_id = :game AND u.bot IS NOT NULL AND c.seat_change IS NULL
                          AND c.sequence IS NOT NULL
                        ORDER BY c.id""")
                .param("game", game).query(String.class).list();
        assertFalse(said.isEmpty());
        for (int line = 0; line < said.size(); line++) {
            val before = said.subList(0, line).lastIndexOf(said.get(line));
            assertTrue(before < 0 || said.subList(before, line).stream().anyMatch(between -> between.contains("Let's save")),
                    said.get(line));
        }
    }

    @Test
    void aPolicyThatThrowsLeavesTheBotItsDefaultAnswers() {
        val host = createUser("Roslin");
        val game = gameWithBots(host);
        val threw = new AtomicBoolean();
        driver.bots(preset -> Bot.of(new Throwing(threw)));
        val deadline = Instant.now().plus(GAME_TIME);
        val random = new Random(SEED);
        val sequence = sessions.journal(game).entries().size();

        for (int answer = 0; answer < 10; answer++) {
            answerNext(game, List.of(PERSON_SEAT), random, deadline);
        }

        assertTrue(threw.get());
        assertTrue(sessions.journal(game).entries().size() > sequence + 10, "the bots answered");
    }

    // The bot thinks while the host undoes: its answer, on the token before the undo, is dropped.
    @Test
    void anAnswerOnAStaleTokenIsDropped() throws InterruptedException {
        val host = createUser("Tigh");
        val game = gameWithBots(host);
        val deadline = Instant.now().plus(GAME_TIME);
        val random = new Random(SEED);
        for (int answer = 0; answer < 5; answer++) {
            answerNext(game, List.of(PERSON_SEAT), random, deadline);
        }
        val asked = turn(game, deadline).orElseThrow();
        val thinking = new CountDownLatch(1);
        val release = new CountDownLatch(1);
        driver.bots(preset -> Bot.of(new Blocking(thinking, release)));
        val stale = driver.activity().stale();

        assertInstanceOf(Accepted.class, answer(game, asked, random));
        // his answer may ask him again before a bot comes: the movement, then the action of his own turn
        while (!thinking.await(1, TimeUnit.SECONDS)) {
            assertTrue(Instant.now().isBefore(deadline), "a bot is asked");
            val again = sessions.status(game, PERSON);
            if (asksThePerson(again)) {
                answer(game, again, random);
            }
        }
        val now = sessions.status(game, PERSON);
        assertInstanceOf(Accepted.class, sessions.undo(game, PERSON, host, now.token()));
        driver.bots(preset -> Bot.standard());
        release.countDown();

        await(() -> driver.activity().stale() > stale, deadline, "the answer on the stale token");
        for (int answer = 0; answer < 5; answer++) {
            answerNext(game, List.of(PERSON_SEAT), random, deadline);
        }
    }

    // The bots answered after him, and would only answer again: the host's undo takes their answers back with his own.
    @Test
    void theHostsUndoGoesBackPastTheBotsAnswersToHisOwn() {
        val host = createUser("Starbuck");
        val game = gameWithBots(host);
        val deadline = Instant.now().plus(GAME_TIME);
        val random = new Random(SEED);
        List<JournalEntry> beforeHisAnswer;
        GameMessage asked;
        boolean botsAnswered;
        do {
            val his = settledTurn(game, deadline);
            beforeHisAnswer = sessions.journal(game).entries();
            assertInstanceOf(Accepted.class, answer(game, his, random));
            val waiting = bundles.find(game).orElseThrow().waitingForPlayerNumbers();
            botsAnswered = offersAChoice(his) && !waiting.isEmpty() && BOTS.containsAll(waiting);
            asked = settledTurn(game, deadline);
        } while (!botsAnswered);

        assertInstanceOf(Accepted.class, sessions.undo(game, PERSON, host, asked.token()));

        val trace = new JournalEntry.Undone(PERSON_SEAT);
        assertEquals(Stream.concat(beforeHisAnswer.stream(), Stream.of(trace)).toList(),
                sessions.journal(game).entries());
        assertTrue(asksThePerson(sessions.status(game, PERSON)), "he is asked again");
    }

    // The start closes the lobby's seats up: Tigh moves to seat 3, which the bot held in the lobby, and plays it.
    @Test
    void theBotsPlayTheSeatsAsTheStartClosedThemUp() {
        val host = createUser("Helo");
        val athena = createUser("Athena");
        val tigh = createUser("Tigh");
        val game = lobby.host(host, "Gaps").id();
        lobby.addBot(game, host, BotPreset.STEADY, 3);
        lobby.join(game, athena, Lobby.Role.PLAYER);
        lobby.join(game, tigh, Lobby.Role.PLAYER);
        lobby.leave(game, athena);

        val started = lobby.start(game, host);

        assertEquals(List.of(host, started.players().get(1).userId(), tigh),
                started.players().stream().map(player -> player.userId()).toList());
        assertNotNull(started.players().get(1).bot());
        val deadline = Instant.now().plus(GAME_TIME);
        val random = new Random(SEED);
        for (int answer = 0; answer < 10; answer++) {
            answerNext(game, List.of(1, 3), random, deadline);
        }
        await(driver::idle, deadline, "the bot to finish");
        assertTrue(driver.memory(game, 2).isPresent(), "the bot played seat 2");
        assertTrue(driver.memory(game, 1).isEmpty() && driver.memory(game, 3).isEmpty(), "and no person's seat");
    }

    // A practice game is a lobby of the user in the first seat and three bots, each of another preset, which the user
    // starts, and the bots play.
    @Test
    void aPracticeGameIsALobbyWithThreeBots() {
        val user = createUser("Kara");

        val practice = lobby.practice(user, "Toaster drill");

        assertEquals(GameStatus.LOBBY, practice.status());
        assertEquals("Toaster drill", practice.name());
        assertEquals(user, practice.players().getFirst().userId());
        assertEquals(List.of(BotPreset.STEADY, BotPreset.BOLD, BotPreset.WARY),
                practice.players().stream().skip(1).map(player -> player.bot()).toList());

        lobby.objective(practice.id(), user, ObjectiveCard.EARTH);
        val started = lobby.start(practice.id(), user);

        assertEquals(GameStatus.RUNNING, started.status());
        assertEquals(ObjectiveCard.EARTH, started.objective());
        answerNext(started.id(), List.of(PERSON_SEAT), new Random(SEED), Instant.now().plus(GAME_TIME));
    }

    // The sandbox's user lets the bot answer the asked seat once: it answers as the user would, with his token.
    @Test
    void theBotAnswersASandboxsAskedSeatOnce() {
        val user = createUser("Baltar");
        val sandbox = sandboxes.start(user, 4, SEED, null);
        val before = sessions.journal(sandbox).entries().size();
        val token = sessions.status(sandbox, Viewer.sandbox()).token();

        val answered = driver.answerOnce(sandbox, token);

        assertInstanceOf(Accepted.class, answered.result());
        assertFalse(answered.answer().reason().isBlank());
        assertTrue(sessions.journal(sandbox).entries().size() > before);
        assertInstanceOf(CommandResult.Rejected.class, driver.answerOnce(sandbox, token).result(), "the token is stale");
    }

    // What the lobby's start does, with a seeded engine.
    private UUID gameWithBots(UUID host) {
        val room = lobby.host(host, "Practice");
        lobby.addBot(room.id(), host, BotPreset.STEADY, null);
        lobby.addBot(room.id(), host, BotPreset.BOLD, null);
        lobby.addBot(room.id(), host, BotPreset.WARY, null);
        val game = room.id();
        lobby.room(game).players().forEach(player -> seats.take(game, player.playerNumber(), player.userId()));
        bundles.playerCount(game, 4);
        sessions.start(game, GameEngine.start(4, SEED));
        return game;
    }

    /**
     * The server stops while the bots think: their tasks are lost, and the sweep at the start wakes the game again.
     *
     * @return whether the game waited for a bot when the person answered, so the restart could happen
     */
    private boolean restart(UUID game, Random random, Instant deadline) {
        val asked = settledTurn(game, deadline);
        val thinking = new AtomicInteger();
        driver.bots(preset -> thinkUntilTheServerStops(thinking));
        assertInstanceOf(Accepted.class, answer(game, asked, random));
        // the bots of a table think one at a time: while one does, the others' tasks wait for him
        await(() -> thinking.get() > 0 || driver.idle(), deadline, "the bots to think");
        val waiting = bundles.find(game).orElseThrow().waitingForPlayerNumbers();
        if (waiting.isEmpty() || !BOTS.containsAll(waiting)) {
            driver.bots(preset -> Bot.standard());
            driver.forgetEverything();
            driver.sweep(game);
            return false;
        }
        assertFalse(driver.idle(), "the bots think");
        driver.forgetEverything();
        sessions.evict(game);
        driver.bots(preset -> Bot.standard());
        assertTrue(driver.idle());
        assertEquals(waiting, bundles.find(game).orElseThrow().waitingForPlayerNumbers(), "the game waits");

        driver.sweep(game);

        return true;
    }

    private static Bot thinkUntilTheServerStops(AtomicInteger thinking) {
        thinking.incrementAndGet();
        try {
            Thread.sleep(GAME_TIME);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new ServerStopped();
    }

    // no exception the driver would go on after: the task is gone with the server
    private static final class ServerStopped extends Error {
    }

    // Seat 1's turn, or none once the game is over.
    private Optional<GameMessage> turn(UUID game, Instant deadline) {
        return turn(game, List.of(1), deadline).map(Asked::message);
    }

    // Seat 1's turn once the bots are done: one that still answers the same simultaneous decision would leave its token
    // stale for an undo, and come into the journal ahead of his answer, where an undo of his leaves it.
    private GameMessage settledTurn(UUID game, Instant deadline) {
        await(driver::idle, deadline, "the bots to finish");
        return turn(game, deadline).orElseThrow();
    }

    private record Asked(int seat, GameMessage message) {
    }

    // The turn of one of the people's seats.
    private Optional<Asked> turn(UUID game, List<Integer> people, Instant deadline) {
        while (bundles.find(game).orElseThrow().status() != GameStatus.FINISHED) {
            assertTrue(Instant.now().isBefore(deadline), "the game waits for nobody");
            for (val seat : people) {
                val status = sessions.status(game, Viewer.player(seat));
                val asked = switch (status.game().input()) {
                    case Decide decide -> decide.player() == seat;
                    case Choose choose -> choose.player() == seat;
                    case null, default -> false;
                };
                if (asked) {
                    return Optional.of(new Asked(seat, status));
                }
            }
            pause();
        }
        return Optional.empty();
    }

    // The next ask of one of the people, answered: asked again where a bot answered the same simultaneous decision
    // first, which leaves the person's token stale as it would leave a client's.
    private void answerNext(UUID game, List<Integer> people, Random random, Instant deadline) {
        while (true) {
            val result = answer(game, turn(game, people, deadline).orElseThrow(), random);
            if (!(result instanceof Rejected rejected && rejected.reason() == Reason.STALE)) {
                assertInstanceOf(Accepted.class, result, result::toString);
                return;
            }
        }
    }

    private static boolean asksThePerson(GameMessage status) {
        return switch (status.game().input()) {
            case Decide decide -> decide.player() == PERSON_SEAT;
            case Choose choose -> choose.player() == PERSON_SEAT;
            case null, default -> false;
        };
    }

    // two answers or more, and not secret: an undo stops there
    private static boolean offersAChoice(GameMessage asked) {
        return switch (asked.game().input()) {
            case Decide decide -> !SecretEvent.class.isAssignableFrom(decide.action()) && decide.answers().only().isEmpty();
            case Choose choose -> choose.options().size() >= 2;
            case null, default -> false;
        };
    }

    private CommandResult answer(UUID game, GameMessage asked, Random random) {
        return answer(game, new Asked(1, asked), random);
    }

    private CommandResult answer(UUID game, Asked asked, Random random) {
        val viewer = Viewer.player(asked.seat());
        val token = asked.message().token();
        return switch (asked.message().game().input()) {
            case Decide decide -> sessions.submit(game, viewer, token,
                    codec.writeEvent(Answers.random(decide.answers(), random)));
            case Choose choose -> {
                val live = IntStream.range(0, choose.options().size())
                        .filter(option -> choose.answers().stream()
                                .noneMatch(answers -> answers.option() == option && answers.answers().isEmpty()))
                        .boxed()
                        .toList();
                yield sessions.choose(game, viewer, token, live.get(random.nextInt(live.size())));
            }
            default -> fail("seat " + asked.seat() + " isn't asked");
        };
    }

    // A bot's memory, folded as the game went, is the memory of its whole log at once.
    private void assertMemoriesFoldAsFromTheStart(UUID game, Instant deadline) {
        await(driver::idle, deadline, "the bots to finish");
        val entries = sessions.journal(game).entries();
        for (val seat : BOTS) {
            val memory = driver.memory(game, seat).orElseThrow();
            val atOnce = new BotMemory(seat);
            val upTo = entries.subList(0, memory.sequence());
            atOnce.fold(LiveUpdateProjection.of(upTo, 0, Viewer.player(seat)), memory.sequence());
            assertEquals(summary(atOnce), summary(memory), "seat " + seat);
        }
    }

    private static String summary(BotMemory memory) {
        return List.of(memory.sequence(), memory.checks().size(), memory.confinements(), memory.seenLoyaltyCards(),
                memory.revealedLoyaltyCards(), memory.revealedCylons(), memory.sleeperAgentPhase()).toString();
    }

    private static void await(BooleanSupplier condition, Instant deadline, String what) {
        await(condition, deadline, () -> what);
    }

    private static void await(BooleanSupplier condition, Instant deadline, Supplier<String> what) {
        while (!condition.getAsBoolean()) {
            assertTrue(Instant.now().isBefore(deadline), () -> "waited in vain for " + what.get());
            pause();
        }
    }

    private static void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail("interrupted");
        }
    }

    private record Throwing(AtomicBoolean threw) implements Policy {

        @Override
        public String name() {
            return "throwing";
        }

        @Override
        public List<Proposal> propose(Situation situation) {
            threw.set(true);
            throw new IllegalStateException("a bug in a policy");
        }
    }

    // Thinks until released, the first time a bot is asked.
    private record Blocking(CountDownLatch thinking, CountDownLatch release) implements Policy {

        @Override
        public String name() {
            return "blocking";
        }

        @Override
        public List<Proposal> propose(Situation situation) {
            if (situation.asked() && thinking.getCount() > 0) {
                thinking.countDown();
                try {
                    release.await(1, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return List.of();
        }
    }
}
