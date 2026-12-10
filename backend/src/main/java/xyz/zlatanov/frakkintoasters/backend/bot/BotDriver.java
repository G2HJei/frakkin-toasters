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
import xyz.zlatanov.frakkintoasters.backend.game.BotView;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameAdvanced;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundles;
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
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.DefaultPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.projection.Viewer.PlayerViewer;

import java.time.Duration;
import java.util.Collection;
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
import java.util.function.Function;

/**
 * Plays the bot seats of the running games. Each seat the game asks gets one task: after the pace it looks at the game
 * as its seat sees it, thinks off the game's lock, and answers through {@link GameSessions} with its token, as a
 * player's connection does. A bot never stalls a game: an answer the game refuses for anything but a stale token
 * becomes the first listed answer, and the sweep wakes a game that waits for a bot without a task.
 */
@Slf4j
@Component
public class BotDriver {

    private static final int MEMORIES = 5_000;
    private static final int GAMES    = 10_000;

    private final GameSessions sessions;
    private final Participants participants;
    private final GameBundles  bundles;
    private final JournalCodec codec;
    private final JdbcClient   jdbc;
    private final boolean      sweeping;
    private volatile Duration  pace;
    private volatile Function<BotPreset, Bot> bots = preset -> Bot.standard();

    // the bot seats of each game, by seat; empty for a game without bots
    private final Cache<UUID, Map<Integer, BotPreset>> seats    = Caffeine.newBuilder()
            .maximumSize(GAMES).expireAfterAccess(Duration.ofHours(6)).build();
    // a seat's memory, whoever holds it: a bot that comes to the seat sees what the seat saw
    private final Cache<SeatKey, Remembered>           memories = Caffeine.newBuilder()
            .maximumSize(MEMORIES).expireAfterAccess(Duration.ofHours(6)).build();
    private final Map<SeatKey, SeatTask>               tasks    = new ConcurrentHashMap<>();
    private final ExecutorService                      executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicLong                           stale    = new AtomicLong();
    private final AtomicLong                           refused  = new AtomicLong();

    record SeatKey(UUID game, int seat) {
    }

    // the memory, and the session's epoch of the log it folded
    private record Remembered(BotMemory memory, long epoch) {
    }

    /**
     * @param stale   the answers given on a token the game had moved past since: dropped
     * @param refused the answers the game refused otherwise, each answered with the first listed answer instead
     */
    public record Activity(long games, int seats, int tasks, long stale, long refused) {
    }

    public BotDriver(GameSessions sessions, Participants participants, GameBundles bundles, JournalCodec codec,
                     JdbcClient jdbc, @Value("${frakkin.bots.pace:1500ms}") Duration pace,
                     @Value("${frakkin.bots.sweeping:true}") boolean sweeping) {
        this.sessions = sessions;
        this.participants = participants;
        this.bundles = bundles;
        this.codec = codec;
        this.jdbc = jdbc;
        this.pace = pace;
        this.sweeping = sweeping;
    }

    /**
     * The time before each answer, the same whatever the bot thought, so the time a bot takes says nothing of its hand.
     */
    public void pace(Duration pace) {
        this.pace = pace;
    }

    // the tests' bots
    void bots(Function<BotPreset, Bot> bots) {
        this.bots = bots;
    }

    /**
     * Whether no seat has a task, queued or running.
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
            return;
        }
        if (bundle.status() != GameStatus.RUNNING) {
            return;
        }
        val bySeat = seats.get(game, this::load);
        memories.asMap().keySet().removeIf(key -> key.game().equals(game) && !bySeat.containsKey(key.seat()));
        wake(game, bundle.waitingForPlayerNumbers(), true);
    }

    private Map<Integer, BotPreset> load(UUID game) {
        val bySeat = new TreeMap<Integer, BotPreset>();
        participants.of(game).stream()
                .filter(participant -> participant.isPlayer() && !participant.isPerson())
                .forEach(bot -> bySeat.put(bot.playerNumber(), bot.bot()));
        return Map.copyOf(bySeat);
    }

    /**
     * @param onlyIdle only a seat without a task: otherwise a seat whose task runs runs it once more afterwards
     */
    private void wake(UUID game, Collection<Integer> players, boolean onlyIdle) {
        val bySeat = seats.get(game, this::load);
        players.stream().filter(bySeat::containsKey).forEach(seat -> schedule(new SeatKey(game, seat), onlyIdle));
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
                    if (!pace.isZero()) {
                        Thread.sleep(pace);
                    }
                    play(key);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    tasks.remove(key, this);
                    return;
                } catch (RuntimeException e) {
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

    private void play(SeatKey key) {
        val preset = seats.get(key.game(), this::load).get(key.seat());
        if (preset == null) {
            return;
        }
        val viewer = new PlayerViewer(key.seat());
        val seen = look(key, viewer).orElse(null);
        if (seen == null) {
            return;
        }
        val view = seen.view();
        val tuning = preset.tuning().jittered(new Random(view.seed() * 31 + key.seat()));
        val input = new BotInput(view.game(), seen.memory(), tuning, Bot.random(view.seed(), key.seat(), view.played()));
        val answer = bots.apply(preset).answer(input);
        answer.fallbacks().forEach(fallback -> log.warn("Bot fallback in game {}, seat {}, sequence {}: {} {} ({})",
                key.game(), key.seat(), view.sequence(), fallback.policy(), fallback.kind(), fallback.why()));
        val result = act(key.game(), viewer, view.token(), answer.move());
        if (result instanceof Rejected rejected && rejected.reason() == Reason.STALE) {
            stale.incrementAndGet();
        } else if (result instanceof Rejected rejected) {
            refused.incrementAndGet();
            log.warn("Game {} refused the bot of seat {} at sequence {}: {} ({}: {})", key.game(), key.seat(),
                    view.sequence(), rejected.message(), answer.policy(), answer.reason());
            val first = DefaultPolicy.firstListed(Situation.of(input)).map(Proposal::move).orElse(new BotMove.Wait());
            if (act(key.game(), viewer, view.token(), first) instanceof Rejected again) {
                log.error("Game {} refused the first listed answer of seat {} at sequence {}: {}", key.game(),
                        key.seat(), view.sequence(), again.message());
            }
        }
    }

    // The seat's log since the last time, folded into its memory; from its start after a miss or an undo.
    private Optional<Seen> look(SeatKey key, PlayerViewer viewer) {
        val remembered = memories.getIfPresent(key);
        var view = remembered == null
                ? sessions.botView(key.game(), viewer, 0, 0)
                : sessions.botView(key.game(), viewer, remembered.memory().sequence(), remembered.epoch());
        if (view.isEmpty()) {
            return Optional.empty();
        }
        if (remembered != null && view.get().from() == remembered.memory().sequence()
                && remembered.memory().fold(view.get().log(), view.get().sequence())) {
            memories.put(key, new Remembered(remembered.memory(), view.get().epoch()));
            return Optional.of(new Seen(view.get(), remembered.memory()));
        }
        val memory = new BotMemory(key.seat());
        memory.intent(remembered == null ? null : remembered.memory().intent());
        if (view.get().from() != 0) {
            view = sessions.botView(key.game(), viewer, 0, 0);
            if (view.isEmpty()) {
                return Optional.empty();
            }
        }
        memory.fold(view.get().log(), view.get().sequence());
        memories.put(key, new Remembered(memory, view.get().epoch()));
        return Optional.of(new Seen(view.get(), memory));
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
        val view = sessions.botView(game, new PlayerViewer(seat), 0, 0).orElse(null);
        if (view == null) {
            return new SandboxAnswer(CommandResult.rejected(Reason.INVALID, "The game is over"), null);
        }
        val memory = new BotMemory(seat);
        memory.fold(view.log(), view.sequence());
        val tuning = BotPreset.DEFAULT.tuning().jittered(new Random(view.seed() * 31 + seat));
        val answer = bots.apply(BotPreset.DEFAULT)
                .answer(new BotInput(view.game(), memory, tuning, Bot.random(view.seed(), seat, view.played())));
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
