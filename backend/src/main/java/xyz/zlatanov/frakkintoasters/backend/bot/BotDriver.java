package xyz.zlatanov.frakkintoasters.backend.bot;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.game.BotView;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameAdvanced;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
import xyz.zlatanov.frakkintoasters.backend.game.GamePoint;
import xyz.zlatanov.frakkintoasters.backend.game.GameSessions;
import xyz.zlatanov.frakkintoasters.backend.game.RoomChanged;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.lobby.Participants;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer;
import xyz.zlatanov.frakkintoasters.bot.BotInput;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.DefaultPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound.Spoke;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.projection.Viewer.PlayerViewer;

import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Plays the bot seats of the running games. Each seat the game asks gets one task: it looks at the game as its seat
 * sees it, thinks off the game's lock, and answers at once through {@link GameSessions} with its token, as a player's
 * connection does: the table plays the answers one line at a time (frontend-table.md), so it doesn't show how long a
 * bot thought. Before one of them answers the bots of the table say in the chat what they have to say ({@link TalkRound}),
 * also where the game asks only people, and it says what it has to of its own answer. A bot never stalls a game: an answer
 * the game refuses for anything but a stale token becomes the first listed answer, a fault in the talk costs only its
 * lines, and the sweep wakes a game that waits for a bot without a task.
 */
@Slf4j
@Component
public class BotDriver {

    private static final int       MEMORIES = 5_000;
    private static final int       GAMES    = 10_000;
    // the key of the task that only has the bots talk, while the game asks none of them
    private static final int       NO_SEAT  = 0;
    // of no session's epoch: a look from here on starts with the log
    private static final GamePoint START    = new GamePoint(0, 0);

    private final GameSessions sessions;
    private final Participants participants;
    private final GameBundles  bundles;
    private final Chat         chat;
    private final JournalCodec codec;
    private final JdbcClient   jdbc;
    private final boolean      sweeping;
    private final boolean      talking;
    private volatile Function<BotPreset, Bot> bots = preset -> Bot.standard();

    // the bot seats of each game, by seat; empty for a game without bots
    private final Cache<UUID, Map<Integer, SeatedBot>> seats    = Caffeine.newBuilder()
            .maximumSize(GAMES).expireAfterAccess(Duration.ofHours(6)).build();
    // a seat's memory, whoever holds it: a bot that comes to the seat sees what the seat saw
    private final Cache<SeatKey, Remembered>           memories = Caffeine.newBuilder()
            .maximumSize(MEMORIES).expireAfterAccess(Duration.ofHours(6)).build();
    private final Cache<UUID, Table>                   tables   = Caffeine.newBuilder()
            .maximumSize(GAMES).expireAfterAccess(Duration.ofHours(6)).build();
    private final Map<SeatKey, SeatTask>               tasks    = new ConcurrentHashMap<>();
    private final ExecutorService                      executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicLong                           stale    = new AtomicLong();
    private final AtomicLong                           refused  = new AtomicLong();

    record SeatKey(UUID game, int seat) {
    }

    private record SeatedBot(UUID userId, BotPreset preset) {
    }

    /**
     * @param at       where the memory's log ends
     * @param lastLine the last line of the chat it heard
     */
    private record Remembered(BotMemory memory, GamePoint at, long lastLine) {
    }

    /**
     * The bots of a game think one at a time: what one of them says the others hear before they answer.
     */
    private static final class Table {

        private final ReentrantLock lock  = new ReentrantLock();
        private       TalkRound     round = new TalkRound();
        // the round's: what the bots said since the point an undo went back to is taken back, so they may say it again
        private       long          epoch;
    }

    /**
     * @param tasks   of the seats, and of the tables that only talk
     * @param stale   the answers given on a token the game had moved past since: dropped
     * @param refused the answers the game refused otherwise, each answered with the first listed answer instead
     */
    public record Activity(long games, int seats, int tasks, long stale, long refused) {
    }

    public BotDriver(GameSessions sessions, Participants participants, GameBundles bundles, Chat chat, JournalCodec codec,
                     JdbcClient jdbc, @Value("${frakkin.bots.sweeping:true}") boolean sweeping,
                     @Value("${frakkin.bots.talking:true}") boolean talking) {
        this.sessions = sessions;
        this.participants = participants;
        this.bundles = bundles;
        this.chat = chat;
        this.codec = codec;
        this.jdbc = jdbc;
        this.sweeping = sweeping;
        this.talking = talking;
    }

    // the tests' bots
    void bots(Function<BotPreset, Bot> bots) {
        this.bots = bots;
    }

    /**
     * Whether no seat and no table has a task, queued or running.
     */
    public boolean idle() {
        return tasks.isEmpty();
    }

    public Activity activity() {
        val withBots = seats.asMap().values().stream().filter(bySeat -> !bySeat.isEmpty()).toList();
        return new Activity(withBots.size(), withBots.stream().mapToInt(Map::size).sum(), tasks.size(), stale.get(),
                refused.get());
    }

    // Under the game's lock: it only queues the seats' tasks, so the command that advanced the game returns with them.
    @EventListener
    void advanced(GameAdvanced advanced) {
        val players = new TreeSet<>(advanced.asked());
        players.addAll(advanced.unasked());
        wake(advanced.gameBundleId(), players, false);
    }

    // Under the game's lock too. A bot that has something to say to it says so at once.
    @EventListener
    void posted(Chat.Posted posted) {
        if (posted.heardOfPerson()) {
            wake(posted.gameBundleId(), List.of(), false);
        }
    }

    // A bot seated or removed, the start, the game's end: the seats are read again from the rows, which the change has
    // committed. Dropped at once, so no seat read before it outlives it: the lobby's seats close up at the start.
    @EventListener
    void roomChanged(RoomChanged changed) {
        seats.invalidate(changed.gameBundleId());
        executor.execute(() -> refresh(changed.gameBundleId()));
    }

    @EventListener(ApplicationReadyEvent.class)
    void ready() {
        if (sweeping) {
            executor.execute(this::sweep);
        }
    }

    @Scheduled(fixedDelayString = "${frakkin.bots.sweep:30s}", initialDelayString = "${frakkin.bots.sweep:30s}")
    void scheduledSweep() {
        if (sweeping) {
            sweep();
        }
    }

    /**
     * Wakes every running game's bot seat the game waits for and that has no task: after a restart, or a task lost.
     */
    public void sweep() {
        sweep(null);
    }

    // one game's sweep, or every game's when null: a test's sweep leaves alone the games of the other contexts
    void sweep(UUID only) {
        jdbc.sql("""
                        SELECT g.id, p.player_number FROM game_bundle g
                        JOIN participant p ON p.game_bundle_id = g.id
                                          AND p.player_number = ANY (g.waiting_for_player_numbers)
                        JOIN app_user u ON u.id = p.user_id AND u.bot IS NOT NULL
                        WHERE g.status = 'RUNNING' AND (CAST(:only AS uuid) IS NULL OR g.id = :only)""")
                .param("only", only)
                .query((row, ignored) -> new SeatKey(row.getObject("id", UUID.class), row.getInt("player_number")))
                .list()
                .forEach(key -> wake(key.game(), List.of(key.seat()), true));
    }

    // what a restart loses: the tasks too
    void forgetEverything() {
        seats.invalidateAll();
        memories.invalidateAll();
        tables.invalidateAll();
        val lost = List.copyOf(tasks.values());
        tasks.clear();
        lost.stream().map(task -> task.future).filter(Objects::nonNull).forEach(future -> future.cancel(true));
    }

    @PreDestroy
    void stop() {
        executor.shutdownNow();
    }

    // Only a running game's seats are read: a lobby's aren't final.
    private void refresh(UUID game) {
        val bundle = bundles.find(game).orElse(null);
        if (bundle == null || bundle.status() == GameStatus.FINISHED) {
            seats.invalidate(game);
            memories.asMap().keySet().removeIf(key -> key.game().equals(game));
            tables.invalidate(game);
            return;
        }
        if (bundle.status() != GameStatus.RUNNING) {
            return;
        }
        val bySeat = seats.get(game, this::load);
        memories.asMap().keySet().removeIf(key -> key.game().equals(game) && !bySeat.containsKey(key.seat()));
        wake(game, bundle.waitingForPlayerNumbers(), true);
    }

    private Map<Integer, SeatedBot> load(UUID game) {
        val bySeat = new TreeMap<Integer, SeatedBot>();
        participants.of(game).stream()
                .filter(participant -> participant.isPlayer() && !participant.isPerson())
                .forEach(bot -> bySeat.put(bot.playerNumber(), new SeatedBot(bot.userId(), bot.bot())));
        return Map.copyOf(bySeat);
    }

    /**
     * The bots among the players answer; without one of them the bots only talk.
     *
     * @param onlyIdle only a seat without a task: otherwise a seat whose task runs runs it once more afterwards
     */
    private void wake(UUID game, Collection<Integer> players, boolean onlyIdle) {
        val bySeat = seats.get(game, this::load);
        val asked = players.stream().filter(bySeat::containsKey).toList();
        asked.forEach(seat -> schedule(new SeatKey(game, seat), onlyIdle));
        if (asked.isEmpty() && talking && !bySeat.isEmpty()) {
            schedule(new SeatKey(game, NO_SEAT), onlyIdle);
        }
    }

    private void schedule(SeatKey key, boolean onlyIdle) {
        tasks.compute(key, (ignored, task) -> {
            if (task != null) {
                task.again |= !onlyIdle;
                return task;
            }
            val created = new SeatTask(key);
            created.future = executor.submit(created);
            return created;
        });
    }

    private final class SeatTask implements Runnable {

        private final    SeatKey   key;
        // guarded by the tasks' compute
        private          boolean   again;
        private volatile Future<?> future;

        SeatTask(SeatKey key) {
            this.key = key;
        }

        @Override
        public void run() {
            do {
                try {
                    play(key);
                } catch (InterruptedException e) {
                    return; // the server stops
                } catch (RuntimeException | Error e) {
                    // an error too: a dead task would keep its seat's place, and nothing would wake the bot again
                    log.error("The bot of game {}, seat {} failed", key.game(), key.seat(), e);
                }
            } while (goesOn());
        }

        private boolean goesOn() {
            return tasks.compute(key, (ignored, task) -> {
                if (task != this) {
                    return task;
                }
                if (again) {
                    again = false;
                    return this;
                }
                return null;
            }) == this;
        }
    }

    private record Seen(BotView view, BotMemory memory) {
    }

    private void play(SeatKey key) throws InterruptedException {
        val table = tables.get(key.game(), ignored -> new Table());
        table.lock.lockInterruptibly();
        try {
            val bySeat = seats.get(key.game(), this::load);
            if (key.seat() == NO_SEAT) {
                // everyone sees when it is time to talk: any seat's look tells
                bySeat.keySet().stream().min(Comparator.naturalOrder()).map(seat -> new SeatKey(key.game(), seat))
                        .ifPresent(any -> look(any).ifPresent(seen -> talk(any, table, seen)));
                return;
            }
            val bot = bySeat.get(key.seat());
            if (bot == null) {
                return;
            }
            val seen = look(key).flatMap(first -> talking ? talk(key, table, first) : Optional.of(first));
            if (seen.isPresent() && !(talking && seen.get().view().afterPeople())) {
                answer(key, bot, seen.get());
            }
        } finally {
            table.lock.unlock();
        }
    }

    /**
     * Has the bots of the table say what they have to say. Where the game moves on meanwhile they go on with where it
     * stands then.
     *
     * @return the seat's look after it
     */
    private Optional<Seen> talk(SeatKey key, Table table, Seen first) {
        var seen = Optional.of(first);
        try {
            while (seen.isPresent() && held(key.game(), table, seen.get())) {
                seen = look(key);
            }
            return seen;
        } catch (RuntimeException e) {
            log.error("The bots of game {} couldn't talk", key.game(), e);
            return look(key);
        }
    }

    // whether there was something to talk about
    private boolean held(UUID game, Table table, Seen seen) {
        val at = seen.view().at();
        if (table.epoch != at.epoch()) {
            table.epoch = at.epoch();
            table.round = new TalkRound();
        }
        val cues = Cue.of(seen.view().game(), seen.memory());
        if (!table.round.due(cues)) {
            return false;
        }
        val bySeat = seats.get(game, this::load);
        table.round.hold(cues, TalkRound.speakers(seen.view().game(), bySeat.keySet()),
                (seat, cue) -> speak(new SeatKey(game, seat), bySeat.get(seat), cue, at));
        return true;
    }

    private Spoke speak(SeatKey key, SeatedBot bot, Cue cue, GamePoint at) {
        val seen = look(key).filter(now -> now.view().at().equals(at)).orElse(null);
        return seen == null ? Spoke.TOO_LATE : say(key, bot, seen, cue.kind(), (speaker, input) -> speaker.say(input, cue));
    }

    private Spoke say(SeatKey key, SeatedBot bot, Seen seen, Object on, BiFunction<Bot, BotInput, Optional<Line>> saying) {
        val view = seen.view();
        final Optional<Line> line;
        try {
            line = saying.apply(bots.apply(bot.preset()),
                    input(key, bot, seen, Bot.talkRandom(view.seed(), key.seat(), view.played())));
        } catch (RuntimeException | Error e) {
            // an error too: it would come back with every try, and the bot never get to its answer
            log.warn("Bot fallback in game {}, seat {}, sequence {}: nothing said on {}", key.game(), key.seat(),
                    view.at().sequence(), on, e);
            return Spoke.NOTHING;
        }
        if (line.isEmpty()) {
            return Spoke.NOTHING;
        }
        return chat.say(key.game(), bot.userId(), key.seat(), LineText.write(line.get()), view.at())
                ? Spoke.A_LINE : Spoke.TOO_LATE;
    }

    private static BotInput input(SeatKey key, SeatedBot bot, Seen seen, Random random) {
        return new BotInput(seen.view().game(), seen.memory(), tuning(bot.preset(), seen.view(), key.seat()), random);
    }

    private static BotTuning tuning(BotPreset preset, BotView view, int seat) {
        return preset.tuning().jittered(new Random(view.seed() * 31 + seat));
    }

    private void answer(SeatKey key, SeatedBot bot, Seen seen) {
        val view = seen.view();
        val viewer = new PlayerViewer(key.seat());
        val input = input(key, bot, seen, Bot.random(view.seed(), key.seat(), view.played()));
        val answer = bots.apply(bot.preset()).answer(input);
        answer.fallbacks().forEach(fallback -> log.warn("Bot fallback in game {}, seat {}, sequence {}: {} {} ({})",
                key.game(), key.seat(), view.at().sequence(), fallback.policy(), fallback.kind(), fallback.why()));
        if (talking) {
            say(key, bot, seen, "its move", (speaker, talk) -> speaker.say(talk, answer.move()));
        }
        val result = act(key.game(), viewer, view.token(), answer.move());
        if (result instanceof Rejected rejected && rejected.reason() == Reason.STALE) {
            stale.incrementAndGet();
        } else if (result instanceof Rejected rejected) {
            refused.incrementAndGet();
            log.warn("Game {} refused the bot of seat {} at sequence {}: {} ({}: {})", key.game(), key.seat(),
                    view.at().sequence(), rejected.message(), answer.policy(), answer.reason());
            val first = DefaultPolicy.firstListed(Situation.of(input)).map(Proposal::move).orElse(new BotMove.Wait());
            if (act(key.game(), viewer, view.token(), first) instanceof Rejected again) {
                log.error("Game {} refused the first listed answer of seat {} at sequence {}: {}", key.game(),
                        key.seat(), view.at().sequence(), again.message());
            }
        }
    }

    // The seat's log and the chat since the last time, folded into its memory; from their start after a miss or an undo.
    private Optional<Seen> look(SeatKey key) {
        val viewer = new PlayerViewer(key.seat());
        val remembered = memories.getIfPresent(key);
        var view = remembered == null
                ? sessions.botView(key.game(), viewer, START, 0)
                : sessions.botView(key.game(), viewer, remembered.at(), remembered.lastLine());
        if (view.isEmpty()) {
            return Optional.empty();
        }
        if (remembered != null && view.get().from() == remembered.at().sequence() && fold(view.get(), remembered.memory())) {
            return Optional.of(seen(key, view.get(), remembered.memory()));
        }
        val memory = new BotMemory(key.seat());
        memory.intent(remembered == null ? null : remembered.memory().intent());
        if (view.get().from() != 0) {
            view = sessions.botView(key.game(), viewer, START, 0);
            if (view.isEmpty()) {
                return Optional.empty();
            }
        }
        fold(view.get(), memory);
        return Optional.of(seen(key, view.get(), memory));
    }

    private static boolean fold(BotView view, BotMemory memory) {
        return memory.fold(view.log(), view.at().sequence(), view.said());
    }

    private Seen seen(SeatKey key, BotView view, BotMemory memory) {
        memories.put(key, new Remembered(memory, view.at(), view.lastLine()));
        return new Seen(view, memory);
    }

    /**
     * What the bot answered for a sandbox, and the game's verdict on it.
     *
     * @param answer none when nobody was asked
     */
    public record SandboxAnswer(CommandResult result, BotAnswer answer) {
    }

    /**
     * The default bot answers the seat a sandbox asks, once, from that seat's own view, as the sandbox's user: with the
     * token he sent, so it goes in as his answer would.
     */
    public SandboxAnswer answerOnce(UUID game, String token) {
        val seat = switch (sessions.status(game, Viewer.sandbox()).game().input()) {
            case Decide decide -> decide.player();
            case Choose choose -> choose.player();
            case null, default -> null;
        };
        if (seat == null) {
            return new SandboxAnswer(CommandResult.rejected(Reason.INVALID, "Nobody is asked"), null);
        }
        val view = sessions.botView(game, new PlayerViewer(seat), START, 0).orElse(null);
        if (view == null) {
            return new SandboxAnswer(CommandResult.rejected(Reason.INVALID, "The game is over"), null);
        }
        val memory = new BotMemory(seat);
        fold(view, memory);
        val answer = bots.apply(BotPreset.DEFAULT).answer(new BotInput(view.game(), memory,
                tuning(BotPreset.DEFAULT, view, seat), Bot.random(view.seed(), seat, view.played())));
        return new SandboxAnswer(act(game, Viewer.sandbox(), token, answer.move()), answer);
    }

    private CommandResult act(UUID game, Viewer viewer, String token, BotMove move) {
        return switch (move) {
            case BotMove.Submit(var event) -> sessions.submit(game, viewer, token, codec.writeEvent(event));
            case BotMove.Anytime(var event) -> sessions.submit(game, viewer, token, codec.writeEvent(event));
            case BotMove.Choose(int option, var ignored) -> sessions.choose(game, viewer, token, option);
            case BotMove.Wait() -> CommandResult.accepted();
        };
    }

    // for the tests: what the bot of a seat remembers
    Optional<BotMemory> memory(UUID game, int seat) {
        return Optional.ofNullable(memories.getIfPresent(new SeatKey(game, seat))).map(Remembered::memory);
    }
}
