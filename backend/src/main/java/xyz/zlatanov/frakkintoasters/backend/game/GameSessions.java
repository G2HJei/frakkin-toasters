package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import xyz.zlatanov.frakkintoasters.backend.achievement.AchievementStore;
import xyz.zlatanov.frakkintoasters.backend.chat.Chat;
import xyz.zlatanov.frakkintoasters.backend.chat.ChatMessages;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Reason;
import xyz.zlatanov.frakkintoasters.backend.game.CommandResult.Rejected;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.EndReason;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.GameStatus;
import xyz.zlatanov.frakkintoasters.backend.game.GameBundle.Pace;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink.Frames;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink.GameMessage;
import xyz.zlatanov.frakkintoasters.backend.game.ProjectionSink.Publication;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.journal.ValueCodec;
import xyz.zlatanov.frakkintoasters.backend.problem.ProblemReports;
import xyz.zlatanov.frakkintoasters.backend.statistics.StatisticsStore;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.Said;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.event.AnytimeEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SandboxEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.InterimProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.backend.game.CommandResult.accepted;
import static xyz.zlatanov.frakkintoasters.backend.game.CommandResult.rejected;

@Slf4j
@Service
public class GameSessions {

    static final String ABANDONED   = "The game was abandoned";
    static final String GAME_OVER   = "The game is over";
    static final String OUT_OF_TIME = "Your time has run out";

    public static final int EXTRA_MINUTES = 30;

    private final GameBundles                         bundles;
    private final SeatResults                         results;
    private final ResponseTimes                       responseTimes;
    private final StatisticsStore                     statistics;
    private final AchievementStore                    achievements;
    private final ProblemReports                      problems;
    private final JournalStore                        store;
    private final ChatMessages                        chat;
    private final PassSettings                        settings;
    private final MoveNotices                         notices;
    private final JournalCodec                        codec;
    private final StateTokens                         tokens;
    private final RandomnessSource                    randomness;
    private final TransactionTemplate                 transaction;
    private final ObjectProvider<ProjectionSink>      sinks;
    private final ApplicationEventPublisher           events;
    private final boolean                             takeOnlyAnswers;
    private final boolean                             loadLiveGames;
    private final Clock                               time;
    // A running game stays until a restart: its engine holds what the journal doesn't, the cards chosen ahead for a
    // skill check. An ended game and a sandbox leave once nobody has them open (release).
    private final ConcurrentHashMap<UUID, GameSession>   cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ReentrantLock> locks = new ConcurrentHashMap<>();

    @Autowired
    public GameSessions(GameBundles bundles, SeatResults results, ResponseTimes responseTimes,
                        StatisticsStore statistics, AchievementStore achievements, ProblemReports problems, JournalStore store,
                        ChatMessages chat, PassSettings settings, MoveNotices notices, JournalCodec codec, StateTokens tokens,
                        RandomnessSource randomness, TransactionTemplate transaction, ObjectProvider<ProjectionSink> sinks,
                        ApplicationEventPublisher events,
                        @Value("${frakkin.take-only-answers:true}") boolean takeOnlyAnswers,
                        @Value("${frakkin.clock.sweeping:true}") boolean loadLiveGames) {
        this(bundles, results, responseTimes, statistics, achievements, problems, store, chat, settings, notices, codec, tokens,
                randomness, transaction, sinks, events, takeOnlyAnswers, loadLiveGames, Clock.systemUTC());
    }

    GameSessions(GameBundles bundles, SeatResults results, ResponseTimes responseTimes, StatisticsStore statistics,
                 AchievementStore achievements, ProblemReports problems, JournalStore store, ChatMessages chat,
                 PassSettings settings, MoveNotices notices, JournalCodec codec, StateTokens tokens, RandomnessSource randomness,
                 TransactionTemplate transaction,
                 ObjectProvider<ProjectionSink> sinks, ApplicationEventPublisher events, boolean takeOnlyAnswers,
                 boolean loadLiveGames, Clock time) {
        this.bundles = bundles;
        this.results = results;
        this.responseTimes = responseTimes;
        this.statistics = statistics;
        this.achievements = achievements;
        this.problems = problems;
        this.store = store;
        this.chat = chat;
        this.settings = settings;
        this.notices = notices;
        this.codec = codec;
        this.tokens = tokens;
        this.randomness = randomness;
        this.transaction = transaction;
        this.sinks = sinks;
        this.events = events;
        this.takeOnlyAnswers = takeOnlyAnswers;
        this.loadLiveGames = loadLiveGames;
        this.time = time;
    }

    // Or a live game nobody opens would stand still after a deploy.
    @EventListener(ApplicationReadyEvent.class)
    void ready() {
        if (loadLiveGames) {
            loadLiveGames();
        }
    }

    void loadLiveGames() {
        for (val id : bundles.runningLive()) {
            try {
                withLock(id, () -> session(id));
            } catch (GameNotAvailableException e) {
                log.info("The live game {} stays closed: {}", id, e.getMessage());
            } catch (RuntimeException e) {
                log.error("The live game {} couldn't be loaded", id, e);
            }
        }
    }

    // While the database is still there: the wait under way is paid up to now, and none until the app is back.
    @EventListener(ContextClosedEvent.class)
    void stopping() {
        for (val session : List.copyOf(cache.values())) {
            if (session.clock().isEmpty()) {
                continue;
            }
            try {
                withLock(session.gameBundleId(), () -> {
                    if (over(session).isEmpty()) {
                        keep(session, session.clock().orElseThrow().at(time.instant()));
                    }
                    return null;
                });
            } catch (RuntimeException e) {
                log.warn("The clock of game {} couldn't be stored", session.gameBundleId(), e);
            }
        }
    }

    public void start(UUID gameBundleId, int playerCount, ObjectiveCard objective, GameOptions options) {
        start(gameBundleId, GameEngine.start(playerCount, randomness.next(), objective, options));
    }

    public void start(UUID gameBundleId, GameEngine engine) {
        withLock(gameBundleId, () -> {
            val session = new GameSession(gameBundleId, withOptions(engine), List.of());
            loadPassModes(session);
            val at = now();
            bundles.find(gameBundleId).filter(bundle -> bundle.pace() == Pace.LIVE).ifPresent(bundle ->
                    session.clock(waiting(session, SeatClock.start(session.view().players().size(),
                            bundle.minutesPerPlayer(), bundles.peoplesSeats(gameBundleId), time.instant()))));
            transaction.executeWithoutResult(ignored -> {
                store.append(gameBundleId, 1, session.journal().entries(), at);
                bundles.seed(gameBundleId, engine.seed().orElse(null));
                bundles.formatVersion(gameBundleId, JournalCodec.FORMAT_VERSION);
                updateSummary(session);
            });
            session.stored(0, at);
            cache.put(gameBundleId, session);
            publish(session, 0, false);
            return null;
        });
    }

    public GameMessage status(UUID gameBundleId, Viewer viewer) {
        return withLock(gameBundleId, () -> handOut(session(gameBundleId), viewer));
    }

    /**
     * Under the game's lock, so the connection neither misses a command nor gets one before them. The consumer must only
     * queue, not send.
     */
    public void connect(UUID gameBundleId, Viewer viewer, Consumer<Frames> register) {
        withLock(gameBundleId, () -> {
            val session = session(gameBundleId);
            register.accept(Frames.ofLog(LiveUpdateProjection.of(session.journal().entries(), session.times(), viewer),
                    handOut(session, viewer), session.report().orElse(null)));
            return null;
        });
    }

    /**
     * A bot's seat, as its connection would see it: the game it gets counts as published to it, so another player's
     * secret answer leaves its token good, as a person's.
     *
     * @param from     where its last look ended: in another epoch, the log and the chat start anew
     * @param lastLine the last line of the chat it heard, 0 for none
     * @return none once the game has ended, or before it started
     */
    public Optional<BotView> botView(UUID gameBundleId, Viewer.PlayerViewer viewer, GamePoint from, long lastLine) {
        return withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return Optional.empty();
            }
            if (over(session).isPresent()) {
                return Optional.empty();
            }
            val entries = session.journal().entries();
            val goesOn = from.epoch() == session.epoch() && from.sequence() <= entries.size();
            val start = goesOn ? from.sequence() : 0;
            val heard = goesOn ? lastLine : 0;
            val message = handOut(session, viewer);
            val seed = session.engine().seed()
                    .orElse(gameBundleId.getMostSignificantBits() ^ gameBundleId.getLeastSignificantBits());
            val lines = chat.saidAfter(gameBundleId, heard);
            val places = lines.isEmpty() ? Map.<Integer, Integer>of()
                    : places(session, lines.stream().map(ChatMessages.Stored::sequence).toList(), viewer);
            val said = lines.stream().map(line -> new Said(places.get(line.sequence()), line.line().playerNumber(),
                    !line.line().bot(), line.line().seatChange() == null ? line.line().text() : null)).toList();
            return Optional.of(new BotView(message.token(), message.game(),
                    LiveUpdateProjection.of(entries, session.times(), start, viewer), start, said,
                    lines.isEmpty() ? heard : lines.getLast().line().id(), session.at(),
                    session.journal().playedSize(), seed, afterPeople(session)));
        });
    }

    private boolean afterPeople(GameSession session) {
        return session.engine().pendingInput()
                .filter(input -> input instanceof AwaitingDecisions(var decisions)
                        && decisions.getFirst().action() == PlayCardsBeforeSkillCheckEvent.class)
                .filter(input -> !bundles.botSeats(session.gameBundleId()).containsAll(input.players()))
                .isPresent();
    }

    /**
     * Whether there are bots at the table who take what the seat says now for a line they know. They listen to nobody
     * without a character, nor to a revealed Cylon.
     */
    public boolean understood(UUID gameBundleId, int playerNumber, String text) {
        return withLock(gameBundleId, () -> {
            val view = session(gameBundleId).view();
            val speaker = view.player(playerNumber);
            return speaker.character() != null && !speaker.isRevealedCylon()
                    && !LineText.read(text, view.players().stream().map(PlayerView::character).filter(Objects::nonNull)
                    .toList()).isEmpty()
                    && !bundles.botSeats(gameBundleId).isEmpty();
        });
    }

    /**
     * What is said at the table, stored while no move comes in: it has its place in the log then.
     *
     * @param say takes where the game stands, {@code null} while none runs: in a lobby, after the end
     */
    public <T> T said(UUID gameBundleId, Function<GamePoint, T> say) {
        return withLock(gameBundleId, () -> {
            GamePoint at = null;
            try {
                val session = session(gameBundleId);
                at = over(session).isPresent() ? null : session.at();
            } catch (GameNotAvailableException e) {
                log.debug("Game {} isn't running: {}", gameBundleId, e.getMessage());
            }
            return say.apply(at);
        });
    }

    /**
     * How many entries of the viewer's log came before each of these points of the journal.
     *
     * @param sequences {@link GamePoint#sequence()}
     * @return none for a game that can't be opened
     */
    public Map<Integer, Integer> entriesBefore(UUID gameBundleId, Collection<Integer> sequences, Viewer viewer) {
        return withLock(gameBundleId, () -> {
            try {
                return places(session(gameBundleId), sequences, viewer);
            } catch (GameNotAvailableException e) {
                return Map.of();
            }
        });
    }

    private static Map<Integer, Integer> places(GameSession session, Collection<Integer> sequences, Viewer viewer) {
        val points = List.copyOf(new TreeSet<>(sequences));
        val places = LiveUpdateProjection.entriesBefore(session.journal().entries(), points, viewer);
        return IntStream.range(0, points.size()).boxed().collect(Collectors.toMap(points::get, places::get));
    }

    public Frames history(UUID gameBundleId, Viewer viewer) {
        return withLock(gameBundleId, () -> {
            val session = session(gameBundleId);
            return Frames.ofLog(LiveUpdateProjection.of(session.journal().entries(), session.times(), viewer),
                    handOut(session, viewer),
                    session.report().orElse(null));
        });
    }

    public CommandResult submit(UUID gameBundleId, Viewer viewer, String token, JsonNode event) {
        if (isAnytime(event)) {
            return anytime(gameBundleId, viewer, token, event);
        }
        return command(gameBundleId, viewer, token, (session, player) -> {
            if (!(session.engine().pendingInput(player).orElse(null) instanceof AwaitingDecision(var decision))) {
                return rejected(Reason.INVALID, "No decision of yours is pending");
            }
            final Event answer;
            try {
                answer = decode(event, decision.action(), player);
            } catch (CodecException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            return run(session, () -> session.engine().submit(player, answer), viewer);
        });
    }

    private CommandResult anytime(UUID gameBundleId, Viewer viewer, String token, JsonNode json) {
        return command(gameBundleId, viewer, token, (session, ignoredAsked) -> {
            final Event event;
            try {
                event = decode(json, AnytimeEvent.class,
                        viewer instanceof Viewer.PlayerViewer(int player) ? player : null);
            } catch (CodecException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val submitter = ((AnytimeEvent) event).playerNumber();
            return run(session, () -> session.engine().submit(submitter, event), viewer);
        });
    }

    private boolean isAnytime(JsonNode json) {
        return json != null && json.isObject() && json.hasNonNull(ValueCodec.KIND) && json.get(ValueCodec.KIND).isString()
                && codec.values().registry().typeOf(json.get(ValueCodec.KIND).stringValue())
                .filter(AnytimeEvent.class::isAssignableFrom)
                .isPresent();
    }

    public CommandResult choose(UUID gameBundleId, Viewer viewer, String token, int option) {
        return command(gameBundleId, viewer, token, (session, player) -> {
            if (!(session.engine().pendingInput(player).orElse(null) instanceof AwaitingChoice(int chooser, var options))) {
                return rejected(Reason.INVALID, "No choice of yours is pending");
            }
            if (option < 0 || option >= options.size()) {
                return rejected(Reason.INVALID, "No option " + option);
            }
            val picked = List.copyOf(options).get(option);
            return run(session, () -> session.engine().choose(player, picked), viewer);
        });
    }

    /**
     * In a sandbox, and the host's in a standard game. The trace it leaves names the host's seat. It goes back past the
     * bots' answers to a person's, which a bot would only give again. What was said since stays in the chat, but the bots
     * hear it no more.
     */
    public CommandResult undo(UUID gameBundleId, Viewer viewer, UUID userId, String token) {
        if (!(viewer instanceof Viewer.Sandbox) && !isHost(gameBundleId, userId)) {
            return rejected(Reason.INVALID, "Only the host undoes");
        }
        val undoer = viewer instanceof Viewer.PlayerViewer(int player) ? player : null;
        return toolCommand(gameBundleId, viewer, token, session -> {
            val arrived = time.instant();
            final int kept;
            try {
                kept = session.engine().undo(undoer, bundles.botSeats(gameBundleId));
            } catch (InvalidActionException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val id = session.gameBundleId();
            // the time stays as it is: the clock isn't the game's
            session.clock().ifPresent(clock -> session.clock(waiting(session, clock.at(arrived))));
            val at = now();
            final List<ChatMessages.Stored> undone;
            try {
                undone = transaction.execute(ignored -> {
                    store.truncate(id, kept);
                    store.append(id, kept + 1, session.journal().entries().subList(kept, session.sequence()), at);
                    updateSummary(session);
                    return chat.undone(id, kept);
                });
            } catch (RuntimeException e) {
                log.error("Game {} couldn't undo to sequence {}", id, session.sequence(), e);
                cache.remove(id);
                return rejected(Reason.FAILURE, "The game couldn't be saved");
            }
            session.stored(kept, at);
            session.openSetSince(null);
            publish(session, session.sequence(), true);
            undone.forEach(line -> events.publishEvent(new Chat.Posted(id, line)));
            return accepted();
        });
    }

    /**
     * The host's in a standard game: the log tells everyone whom a secret pause waits for, under the host's name. It
     * answers nothing, and the pause itself still names nobody. A bot is never who holds up the game.
     */
    public CommandResult revealWaitedFor(UUID gameBundleId, Viewer viewer, UUID userId, String token) {
        if (!isHost(gameBundleId, userId)) {
            return rejected(Reason.INVALID, "Only the host reveals whom the game waits for");
        }
        val revealer = viewer instanceof Viewer.PlayerViewer(int player) ? player : null;
        return toolCommand(gameBundleId, viewer, token,
                session -> run(session, () -> session.engine().revealWaitedFor(revealer, bundles.botSeats(gameBundleId)),
                        passModes(session), null));
    }

    /**
     * Every seat of a live game gets {@link #EXTRA_MINUTES} more, one at 0 too, and the log tells everyone.
     *
     * @param playerNumber the host's seat, {@code null} without one or for a vote
     * @param voted        whether the players voted for it, and not the host alone
     */
    public CommandResult addTime(UUID gameBundleId, Integer playerNumber, boolean voted) {
        return withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val over = over(session);
            if (over.isPresent()) {
                return over.get();
            }
            if (session.clock().isEmpty()) {
                return rejected(Reason.INVALID, "Only a live game has a clock");
            }
            return run(session, () -> session.engine().addTime(playerNumber, voted, EXTRA_MINUTES), passModes(session), null);
        });
    }

    /**
     * @return the seats of each live game whose player has no time left, which is stored
     */
    public Map<UUID, List<Integer>> outOfTime() {
        val found = new HashMap<UUID, List<Integer>>();
        for (val session : List.copyOf(cache.values())) {
            if (session.clock().isEmpty()) {
                continue;
            }
            withLock(session.gameBundleId(), () -> {
                // one that ended or left the memory since has no clock running
                if (cache.get(session.gameBundleId()) != session || over(session).isPresent()) {
                    return null;
                }
                val clock = session.clock().orElseThrow().at(time.instant());
                if (!clock.outOfTime().isEmpty()) {
                    keep(session, clock);
                    found.put(session.gameBundleId(), clock.outOfTime());
                }
                return null;
            });
        }
        return found;
    }

    /**
     * A live game's clock as it stands, to a connection that comes to the table: under the game's lock, so a new turn
     * that comes meanwhile reaches it after it. The consumer must only queue.
     */
    public void clock(UUID gameBundleId, Consumer<SeatClock> send) {
        withLock(gameBundleId, () -> {
            session(gameBundleId).clock().map(clock -> clock.at(time.instant())).ifPresent(send);
            return null;
        });
    }

    public CommandResult inject(UUID gameBundleId, Viewer viewer, String token, JsonNode event) {
        if (!(viewer instanceof Viewer.Sandbox)) {
            return rejected(Reason.INVALID, "Setup is only for a sandbox");
        }
        return toolCommand(gameBundleId, viewer, token, session -> {
            final SandboxEvent setup;
            try {
                setup = (SandboxEvent) decode(event, SandboxEvent.class, null);
            } catch (CodecException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            return run(session, () -> session.engine().inject(setup), viewer);
        });
    }

    /**
     * A seat's player sets his toggles, a sandbox's user every seat's. The row and the engine change together, and the
     * pause the game stands at passes if they skip it now: as a pass of the engine it is no input, and needs no token.
     */
    public CommandResult changePassModes(UUID gameBundleId, Viewer viewer, PassModes modes) {
        if (!(viewer instanceof Viewer.PlayerViewer) && !(viewer instanceof Viewer.Sandbox)) {
            return rejected(Reason.INVALID, "An observer doesn't play");
        }
        return withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val over = over(session);
            if (over.isPresent()) {
                return over.get();
            }
            if (outOfTime(session, viewer)) {
                return rejected(Reason.INVALID, OUT_OF_TIME); // they could answer for him
            }
            val expected = passModes(session);
            if (viewer instanceof Viewer.PlayerViewer(int seat)) {
                expected.put(seat, modes);
            } else {
                expected.replaceAll((seat, ignored) -> modes);
            }
            return run(session, () -> session.engine().changePassModes(expected), expected, null);
        });
    }

    /**
     * A player chooses the cards the engine puts into the skill check for him once it asks him, while the players before
     * him decide, or takes them back (no event). A setting, not an answer: no token, only his own projection shows them,
     * and nothing is journaled or stored, so a restore (a redeploy) loses them. They are judged as his answer would be
     * now, and a "Pass once" of the cards into a check they drop is stored as a pass's is.
     */
    public CommandResult chooseCardsAhead(UUID gameBundleId, Viewer viewer, UUID userId, JsonNode event) {
        if (!(viewer instanceof Viewer.PlayerViewer(int seat))) {
            return rejected(Reason.INVALID, "Only a seat's player chooses cards ahead");
        }
        return withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val over = over(session);
            if (over.isPresent()) {
                return over.get();
            }
            final List<SkillCard> cards;
            try {
                cards = event == null || event.isNull()
                        ? List.of()
                        : ((PlayCardsIntoSkillCheckEvent) decode(event, PlayCardsIntoSkillCheckEvent.class, seat)).skillCards();
            } catch (CodecException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            return run(session, () -> {
                session.engine().chooseCardsAhead(seat, cards);
                session.cardsAheadBy(seat, cards.isEmpty() ? null : userId);
            }, viewer);
        });
    }

    /**
     * A seat of a running game changed hands: it takes its new holder's toggles, none while it waits for one, and loses
     * the cards its last holder chose ahead. A pass they make is the engine's, as after a change. A live game's clock
     * runs only for a person.
     */
    public void seatsChanged(UUID gameBundleId) {
        withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return null;
            }
            if (over(session).isPresent()) {
                return null;
            }
            session.cardsAheadBy().forEach((seat, user) -> {
                if (!settings.holder(gameBundleId, seat, false).equals(Optional.of(user))) {
                    session.engine().chooseCardsAhead(seat, List.of());
                    session.cardsAheadBy(seat, null);
                }
            });
            if (session.sandbox()) {
                return null;
            }
            bundles.seatsChanged(gameBundleId);
            session.clock().ifPresent(clock ->
                    keep(session, clock.at(time.instant()).heldBy(bundles.peoplesSeats(gameBundleId))));
            val held = settings.load(gameBundleId, session.view().players().size()).bySeat();
            val expected = passModes(session);
            expected.replaceAll((seat, ignored) -> held.getOrDefault(seat, PassModes.NONE));
            if (!expected.equals(passModes(session))) {
                run(session, () -> session.engine().changePassModes(expected), expected, null);
            }
            return null;
        });
    }

    /**
     * The toggles of a player or a sandbox's user, to his connection as it comes to the table: under the game's lock, so
     * a change that comes meanwhile reaches it after them. The consumer must only queue.
     */
    public void passModes(UUID gameBundleId, Viewer viewer, UUID userId, Consumer<PassModes> send) {
        if (!(viewer instanceof Viewer.PlayerViewer) && !(viewer instanceof Viewer.Sandbox)) {
            return;
        }
        withLock(gameBundleId, () -> {
            settings.of(gameBundleId, userId).ifPresent(send);
            return null;
        });
    }

    private ProjectionSink sink() {
        return sinks.getIfAvailable(() -> ProjectionSink.NONE);
    }

    private boolean isHost(UUID gameBundleId, UUID userId) {
        return userId != null && bundles.find(gameBundleId)
                .filter(bundle -> bundle.mode() == GameBundle.GameMode.STANDARD && userId.equals(bundle.hostUserId()))
                .isPresent();
    }

    // A tool of the sandbox or the host, which answers no input: it needs no seat.
    private CommandResult toolCommand(UUID gameBundleId, Viewer viewer, String token,
                                      Function<GameSession, CommandResult> command) {
        return withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val over = over(session);
            if (over.isPresent()) {
                return over.get();
            }
            if (!tokens.matches(token, gameBundleId, session.sequence()) && !seesTheSame(session, viewer, token)) {
                return new Rejected(Reason.STALE, "The game has moved on", handOut(session, viewer));
            }
            return command.apply(session);
        });
    }

    /**
     * An abandoned game is deleted. One a problem was reported from only ends, out of every list, as the report needs its
     * journal: whoever opens it by its address sees it as it stood, so nothing is revealed. A game that was won before the
     * abandon came stays: a vote passes before the game's lock is taken, so a command may end the game in between.
     *
     * @return whether the game is gone for its players
     */
    public boolean abandon(UUID gameBundleId) {
        return delete(gameBundleId, Disconnect.ABANDONED, () -> {
            // the row's lock holds off a report until the rows are gone, and the check sees one that came before it
            val bundle = bundles.findForUpdate(gameBundleId);
            if (bundle.isEmpty() || bundle.get().mode() == GameBundle.GameMode.STANDARD
                    && bundle.get().status() == GameStatus.FINISHED) {
                return false;
            }
            statistics.unfinished(gameBundleId);
            if (problems.reported(gameBundleId)) {
                bundles.end(gameBundleId, EndReason.ABANDONED);
                bundles.forgetRematch(gameBundleId);
            } else {
                bundles.delete(gameBundleId);
            }
            return true;
        });
    }

    public void disconnect(UUID gameBundleId, UUID userId, Disconnect why) {
        sinks.getIfAvailable(() -> ProjectionSink.NONE).disconnect(gameBundleId, userId, why);
    }

    public void disconnectEveryone(UUID gameBundleId, Disconnect why) {
        sinks.getIfAvailable(() -> ProjectionSink.NONE).disconnectEveryone(gameBundleId, why);
    }

    public Journal journal(UUID gameBundleId) {
        return withLock(gameBundleId, () -> session(gameBundleId).journal());
    }

    public void evict(UUID gameBundleId) {
        cache.remove(gameBundleId);
    }

    /**
     * Drops an ended game or a sandbox from memory once nobody has it open: the next use restores it
     * from its journal.
     */
    public void release(UUID gameBundleId) {
        val lock = locks.get(gameBundleId);
        // a connection that fell behind closes in the thread of the command publishing to it: the sweep comes back
        if (!cache.containsKey(gameBundleId) || lock != null && lock.isHeldByCurrentThread()) {
            return;
        }
        withLock(gameBundleId, () -> {
            val session = cache.get(gameBundleId);
            if (session != null && (session.sandbox() || session.closed() || ended(session))
                    && sink().connected(gameBundleId).isEmpty()) {
                cache.remove(gameBundleId);
            }
            return null;
        });
    }

    // the ones that ended, or were read, while nobody had them open
    public void releaseAll() {
        List.copyOf(cache.keySet()).forEach(this::release);
    }

    /**
     * Deletes a game under its lock, so no command runs meanwhile, and closes the connections of whoever still has it
     * open. The finished game whose rematch it was offers a new one.
     *
     * @param rows in the transaction: deletes the game's rows if it still is one to delete, and says whether it did
     */
    public boolean delete(UUID gameBundleId, BooleanSupplier rows) {
        return delete(gameBundleId, Disconnect.DELETED, rows);
    }

    private boolean delete(UUID gameBundleId, Disconnect why, BooleanSupplier rows) {
        val rematchOf = bundles.rematchOf(gameBundleId);
        val deleted = withLock(gameBundleId, () -> {
            val done = Boolean.TRUE.equals(transaction.execute(ignored -> rows.getAsBoolean()));
            if (done) {
                cache.remove(gameBundleId);
            }
            return done;
        });
        if (deleted) {
            locks.remove(gameBundleId);
            disconnectEveryone(gameBundleId, why);
            rematchOf.forEach(game -> events.publishEvent(new RoomChanged(game)));
        }
        return deleted;
    }

    public long cachedGames() {
        return cache.size();
    }

    private interface PlayerCommand {
        CommandResult apply(GameSession session, int player);
    }

    private CommandResult command(UUID gameBundleId, Viewer viewer, String token, PlayerCommand command) {
        // only a seat's player and a sandbox's user play: an observer, of a sandbox too, answers nothing
        if (!(viewer instanceof Viewer.PlayerViewer) && !(viewer instanceof Viewer.Sandbox)) {
            return rejected(Reason.INVALID, "An observer doesn't play");
        }
        return withLock(gameBundleId, () -> {
            final GameSession session;
            try {
                session = session(gameBundleId);
            } catch (GameNotAvailableException e) {
                return rejected(Reason.INVALID, e.getMessage());
            }
            val over = over(session);
            if (over.isPresent()) {
                return over.get();
            }
            if (outOfTime(session, viewer)) {
                return rejected(Reason.INVALID, OUT_OF_TIME);
            }
            if (!tokens.matches(token, gameBundleId, session.sequence()) && !seesTheSame(session, viewer, token)
                    && !asksHimStill(session, viewer, token)) {
                return new Rejected(Reason.STALE, "The game has moved on", handOut(session, viewer));
            }
            if (viewer instanceof Viewer.PlayerViewer(int player)) {
                return command.apply(session, player);
            }
            val pending = session.engine().pendingInput();
            if (pending.isEmpty()) {
                return rejected(Reason.INVALID, GAME_OVER);
            }
            return command.apply(session, pending.get().players().getFirst()); // a sandbox answers a set in its order
        });
    }

    // Another player's secret answer sends the viewer nothing, so his token names an earlier sequence. It still names
    // what he answers while the game he may see is the one he was sent with it: a rejection would tell him that someone
    // answered.
    private boolean seesTheSame(GameSession session, Viewer viewer, String token) {
        return session.published(viewer)
                .filter(sent -> tokens.matches(token, session.gameBundleId(), sent.sequence()))
                .filter(sent -> sent.game().equals(message(session, viewer).game()))
                .isPresent();
    }

    // Several players answer an open set of decisions at once: the answer of one crosses another's, who is asked the same
    // before it and after.
    private boolean asksHimStill(GameSession session, Viewer viewer, String token) {
        return viewer instanceof Viewer.PlayerViewer(int player)
                && openSet(session).flatMap(set -> set.decisionOf(player)).isPresent()
                && session.openSetSince().stream()
                .flatMapToInt(since -> IntStream.range(since, session.sequence()))
                .anyMatch(sequence -> tokens.matches(token, session.gameBundleId(), sequence));
    }

    private static Optional<AwaitingDecisions> openSet(GameSession session) {
        return session.engine().pendingInput()
                .filter(AwaitingDecisions.class::isInstance)
                .map(AwaitingDecisions.class::cast)
                .filter(set -> !set.secret());
    }

    private static boolean onlyAnswers(AwaitingDecisions before, AwaitingDecisions after) {
        return after.decisions().size() < before.decisions().size() && before.decisions().containsAll(after.decisions());
    }

    private CommandResult run(GameSession session, Runnable input, Viewer viewer) {
        return run(session, input, passModes(session),
                viewer instanceof Viewer.PlayerViewer(int player) ? player : null);
    }

    /**
     * @param expected each seat's auto-pass toggles unless a pass uses its "Pass once" up: as they are, or as the input
     *                 sets them
     * @param mover    the seat whose player makes the move: none for a setting, a change of the seats or a sandbox's user
     */
    private CommandResult run(GameSession session, Runnable input, Map<Integer, PassModes> expected, Integer mover) {
        val id = session.gameBundleId();
        val arrived = time.instant();
        val before = session.sequence();
        val setBefore = openSet(session);
        val askedBefore = asked(session);
        val aheadBefore = ahead(session, askedBefore);
        val ended = ended(session);
        val modesBefore = passModes(session);
        try {
            input.run();
        } catch (InvalidActionException e) {
            return rejected(Reason.INVALID, e.getMessage());
        } catch (RuntimeException e) {
            // The engine rolled back: nothing changed, nothing to store.
            log.error("Game {} failed at sequence {}", id, before, e);
            return rejected(Reason.FAILURE, e instanceof FrakCallTheAdmiralException ? e.getMessage() : "The game failed");
        }
        val entries = session.journal().entries().subList(before, session.sequence());
        // The wait it ends is paid up to its arrival, the next one begins once it ran.
        session.clock().ifPresent(clock -> session.clock(waiting(session, changedBy(entries, clock.at(arrived)))));
        val at = now();
        val passes = new ArrayList<SavedPass>();
        try {
            transaction.executeWithoutResult(ignored -> {
                store.append(id, before + 1, entries, at);
                if (!ended && ended(session)) {
                    // first, as it reads the report the summary writes the results of
                    recordEnd(session, at);
                }
                if (entries.isEmpty()) {
                    // cards chosen ahead, or toggles that pass nothing: no move, so updated_at stays
                    session.clock().ifPresent(clock -> bundles.time(id, clock));
                } else {
                    updateSummary(session);
                }
                // a "Pass once" is stored used up with its pass, so a restore doesn't give it back
                passes.addAll(passChanges(session, modesBefore, expected));
                passes.forEach(pass -> settings.save(id, pass.userId(), pass.modes()));
                val asked = asked(session);
                notices.keepOnly(id, stillWaiting(askedBefore, asked, mover),
                        stillWaiting(aheadBefore, ahead(session, asked), mover));
            });
        } catch (RuntimeException e) {
            // The engine is ahead of the stored journal, so the next command restores the game from the rows.
            log.error("Game {} couldn't store the entries from sequence {}", id, before + 1, e);
            cache.remove(id);
            return rejected(Reason.FAILURE, "The game couldn't be saved");
        }
        session.stored(before, at);
        session.openSetSince(openSet(session)
                .map(set -> setBefore.filter(asked -> onlyAnswers(asked, set))
                        .flatMap(ignored -> session.openSetSince())
                        .orElse(session.sequence()))
                .orElse(null));
        publish(session, before, false);
        passes.forEach(pass -> sink().passModes(id, pass.userId(), pass.modes()));
        session.clock().filter(ignored -> entries.stream().anyMatch(GameSessions::changesTheClock))
                .ifPresent(clock -> sink().clock(id, clock));
        if (!ended && ended(session)) {
            // the room shows the game's status and winner
            events.publishEvent(new RoomChanged(id));
        }
        return accepted();
    }

    // the log's times are to the second
    private Instant now() {
        return time.instant().truncatedTo(ChronoUnit.SECONDS);
    }

    private void keep(GameSession session, SeatClock clock) {
        bundles.time(session.gameBundleId(), clock);
        session.clock(clock);
    }

    // The clock goes on for whom the game asks now: nobody once it is over.
    private SeatClock waiting(GameSession session, SeatClock clock) {
        val input = session.closed() ? Optional.<PendingInput>empty() : session.engine().pendingInput();
        return clock.asking(input.map(PendingInput::players).orElse(List.of()),
                input.map(PendingInput::secret).orElse(false), time.instant());
    }

    private static SeatClock changedBy(List<JournalEntry> entries, SeatClock before) {
        var clock = before;
        for (val entry : entries) {
            clock = switch (entry) {
                case JournalEntry.TimeAdded added -> clock.plus(added.minutes());
                case JournalEntry.FactRecorded(int ignored, GameFact.TurnStarted started) -> clock.newTurn();
                default -> clock;
            };
        }
        return clock;
    }

    private static boolean changesTheClock(JournalEntry entry) {
        return entry instanceof JournalEntry.TimeAdded
                || entry instanceof JournalEntry.FactRecorded(int ignored, GameFact.TurnStarted started);
    }

    // Whether the sweep that takes his seat came by or not.
    private boolean outOfTime(GameSession session, Viewer viewer) {
        return viewer instanceof Viewer.PlayerViewer(int seat)
                && session.clock().filter(clock -> clock.at(time.instant()).outOfTime(seat)).isPresent();
    }

    private static boolean ended(GameSession session) {
        return session.view().outcome().isPresent();
    }

    // A finished game takes no command: not even an undo. Its chat goes on, outside the game.
    private static Optional<CommandResult> over(GameSession session) {
        if (session.closed()) {
            return Optional.of(rejected(Reason.INVALID, ABANDONED));
        }
        return ended(session) ? Optional.of(rejected(Reason.INVALID, GAME_OVER)) : Optional.empty();
    }

    private GameSession session(UUID gameBundleId) {
        val cached = cache.get(gameBundleId);
        if (cached != null) {
            return cached;
        }
        val bundle = bundles.find(gameBundleId)
                .orElseThrow(() -> new GameNotAvailableException("No such game"));
        if (bundle.status() == GameStatus.LOBBY) {
            throw new GameNotAvailableException("The game hasn't started");
        }
        if (!bundle.openable()) {
            throw new GameNotAvailableException("The game was saved by another version (format " + bundle.formatVersion()
                    + "), this one reads format " + JournalCodec.FORMAT_VERSION);
        }
        val stored = store.load(gameBundleId);
        val journal = stored.journal();
        val engine = bundle.seed() == null ? GameEngine.restore(journal) : GameEngine.restore(journal, bundle.seed());
        val session = new GameSession(gameBundleId, withOptions(engine), stored.times());
        loadPassModes(session);
        if (bundle.abandoned()) {
            session.close();
        }
        if (bundle.timeLeft() != null) {
            session.clock(waiting(session, new SeatClock(bundle.timeLeft(), bundle.timeShown(),
                    bundles.peoplesSeats(gameBundleId), Set.of(), false, time.instant())));
        }
        cache.put(gameBundleId, session);
        return session;
    }

    // From the engine's next input on: the pause it stands at stays, so a restored game is still the stored one.
    private GameEngine withOptions(GameEngine engine) {
        return takeOnlyAnswers ? engine.takeOnlyAnswers() : engine;
    }

    // The participants' auto-pass toggles, also from the next input on: loading a game writes nothing.
    private void loadPassModes(GameSession session) {
        val seats = settings.load(session.gameBundleId(), session.view().players().size());
        session.sandbox(seats.shared());
        seats.bySeat().forEach(session.engine()::withPassModes);
    }

    private static Map<Integer, PassModes> passModes(GameSession session) {
        val modes = new HashMap<Integer, PassModes>();
        for (int seat = 1; seat <= session.view().players().size(); seat++) {
            modes.put(seat, session.engine().passModes(seat));
        }
        return modes;
    }

    private record SavedPass(UUID userId, PassModes modes) {
    }

    /**
     * The rows a call changed: each seat's whose toggles changed, by a change or a "Pass once" a pass used up, goes to
     * its holder. A sandbox's one row loses the "Pass once" any seat used up, and every seat gets it.
     *
     * @param expected each seat's toggles unless a pass used its "Pass once" up: as they were, or as the call set them
     */
    private List<SavedPass> passChanges(GameSession session, Map<Integer, PassModes> before,
                                        Map<Integer, PassModes> expected) {
        val after = passModes(session);
        if (after.equals(before) && expected.equals(before)) {
            return List.of();
        }
        val id = session.gameBundleId();
        if (session.sandbox()) {
            val modes = after.equals(expected) ? expected.get(1) : expected.get(1).usedUp();
            for (val seat : after.keySet()) {
                session.engine().withPassModes(seat, modes);
            }
            if (modes.equals(before.get(1))) {
                return List.of();
            }
            return settings.holder(id, 1, true).map(user -> List.of(new SavedPass(user, modes))).orElse(List.of());
        }
        val saved = new ArrayList<SavedPass>();
        for (val seat : after.keySet()) {
            if (!after.get(seat).equals(before.get(seat))) {
                settings.holder(id, seat, false).ifPresent(user -> saved.add(new SavedPass(user, after.get(seat))));
            }
        }
        return saved;
    }

    // The type has to fit the decision before anything else is read, and the player comes from the connection.
    private Event decode(JsonNode json, Class<?> action, Integer player) {
        if (json == null || !json.isObject() || !json.hasNonNull(ValueCodec.KIND) || !json.get(ValueCodec.KIND).isString()) {
            throw new CodecException("An event needs a " + ValueCodec.KIND);
        }
        val kind = json.get(ValueCodec.KIND).stringValue();
        val type = codec.values().registry().typeOf(kind)
                .orElseThrow(() -> new CodecException("Unknown event " + kind));
        if (!action.isAssignableFrom(type) || !type.isRecord()) {
            throw new CodecException("The decision needs a " + action.getSimpleName() + ", not a " + kind);
        }
        val copy = (ObjectNode) json.deepCopy();
        if (player != null && PlayerEvent.class.isAssignableFrom(type)) {
            copy.put("playerNumber", player);
        }
        return codec.readEvent(copy, Event.class);
    }

    // The command that ends the game writes its results too: nothing undoes an ending. Before it, the characters, which a
    // player's page shows of his running games, whenever one changes (a pick, an execution, an undo in a sandbox).
    private void updateSummary(GameSession session) {
        val view = session.view();
        val outcome = view.outcome();
        val input = session.engine().pendingInput();
        bundles.updateSummary(session.gameBundleId(),
                outcome.isPresent() ? GameStatus.FINISHED : GameStatus.RUNNING,
                view.turn().number(),
                outcome.orElse(null),
                input.map(PendingInput::players).orElse(List.of()),
                input.map(PendingInput::secret).orElse(false));
        session.clock().ifPresent(clock -> bundles.time(session.gameBundleId(), clock));
        if (outcome.isPresent()) {
            session.report().ifPresent(report -> results.won(session.gameBundleId(), report));
        } else {
            recordCharacters(session);
        }
    }

    /**
     * What a game played to its end leaves for the players' pages and the site's.
     *
     * @param endedAt when the entries of the command that ended it are stored
     */
    private void recordEnd(GameSession session, Instant endedAt) {
        val times = new ArrayList<>(session.times());
        while (times.size() < session.sequence()) {
            times.add(endedAt);
        }
        statistics.table(session.gameBundleId()).ifPresent(table -> session.tally(table.holders(times)).ifPresent(tally -> {
            statistics.add(table.won(tally));
            achievements.award(session.gameBundleId(), table.finished(tally), endedAt);
        }));
        recordResponses(session, times);
    }

    /**
     * Only of a play-by-email game among people: nobody waits for the player of a practice game, and a live one has its
     * clock. A fault in reading them never keeps the game from ending.
     */
    private void recordResponses(GameSession session, List<Instant> times) {
        val id = session.gameBundleId();
        val bundle = bundles.find(id).orElseThrow();
        if (bundle.mode() != GameBundle.GameMode.STANDARD || bundle.pace() != Pace.PBEM || bundle.practice()) {
            return;
        }
        final List<Response> responses;
        try {
            responses = Response.of(session.journal(), times);
        } catch (RuntimeException e) {
            log.error("The response times of game {} couldn't be read", id, e);
            return;
        }
        responseTimes.record(id, responses);
    }

    private void recordCharacters(GameSession session) {
        val characters = session.view().allPlayers().stream().map(player -> player.character()).toList();
        if (!characters.equals(session.recordedCharacters())) {
            results.characters(session.gameBundleId(), session.view());
            session.recordedCharacters(characters);
        }
    }

    private GameMessage message(GameSession session, Viewer viewer) {
        val token = tokens.token(session.gameBundleId(), session.sequence());
        if (session.closed()) {
            return new GameMessage(token, GameProjection.withoutOffers(session.view(), viewer));
        }
        val engine = session.engine();
        return new GameMessage(token,
                GameProjection.of(session.view(), engine.pendingInput(), engine.pendingScope(), viewer, engine::cardsAhead));
    }

    // The viewer's connection gets the current game, which every other connection of his has already: so it counts as
    // published, and a command that changes nothing he may see sends him nothing.
    private GameMessage handOut(GameSession session, Viewer viewer) {
        val message = message(session, viewer);
        session.publish(viewer, message.game());
        return message;
    }

    /**
     * A viewer for whom nothing visible changed gets nothing, so a secret interrupt window stays silent for the others.
     */
    void publish(GameSession session, int fromSequence, boolean replacesLog) {
        val entries = session.journal().entries();
        val built = new HashMap<Viewer, Optional<Frames>>();
        if (replacesLog) {
            session.forgetPublished();
        }
        val report = replacesLog || endsIn(entries, fromSequence) ? session.report().orElse(null) : null;
        sinks.getIfAvailable(() -> ProjectionSink.NONE).publish(session.gameBundleId(), new Publication() {
            @Override
            public Optional<Frames> forViewer(Viewer viewer) {
                return built.computeIfAbsent(viewer,
                        ignored -> frames(session, entries, fromSequence, viewer, replacesLog, report));
            }

            @Override
            public boolean replacesLog() {
                return replacesLog;
            }
        });
        if (!session.closed() && !ended(session)) {
            val view = session.view();
            val unasked = view.players().stream()
                    .filter(player -> !player.motiveCards().cards().isEmpty())
                    .map(player -> player.number())
                    .toList();
            val asked = asked(session);
            events.publishEvent(new GameAdvanced(session.gameBundleId(), session.sequence(), asked, unasked,
                    ahead(session, asked)));
        }
    }

    private static List<Integer> asked(GameSession session) {
        return session.engine().pendingInput().map(PendingInput::players).orElse(List.of());
    }

    // Whose wait goes on, so what they were told of it still holds. The mover saw it.
    private static List<Integer> stillWaiting(List<Integer> before, List<Integer> after, Integer mover) {
        return after.stream().filter(seat -> before.contains(seat) && !seat.equals(mover)).toList();
    }

    // Not who chose his cards already or passes the check once: the engine answers for him, though he may still change it.
    private static List<Integer> ahead(GameSession session, List<Integer> asked) {
        val engine = session.engine();
        return session.view().players().stream()
                .map(player -> player.number())
                .filter(seat -> !asked.contains(seat) && engine.cardsAhead(seat).filter(ahead -> ahead.cards().isEmpty()).isPresent()
                        && engine.passModes(seat).modeOf(PassToggles.CARDS_INTO_CHECK) != PassMode.PASS_ONCE)
                .toList();
    }

    private Optional<Frames> frames(GameSession session, List<JournalEntry> entries,
                                    int fromSequence, Viewer viewer, boolean replacesLog, GameReport report) {
        val message = message(session, viewer);
        val previous = session.published(viewer).map(GameSession.Published::game);
        if (replacesLog) {
            session.publish(viewer, message.game());
            return Optional.of(Frames.ofLog(LiveUpdateProjection.of(entries, session.times(), viewer), message, report));
        }
        val update = LiveUpdateProjection.of(entries, session.times(), fromSequence, viewer);
        if (update.isEmpty() && previous.equals(Optional.of(message.game())) && report == null) {
            return Optional.empty(); // he keeps the token he has
        }
        session.publish(viewer, message.game());
        return Optional.of(Frames.ofUpdate(update.isEmpty() ? null : update,
                interim(session, entries, fromSequence, viewer, update), message, report));
    }

    // The table shows the move in one step without them, so a fault here never holds up the game.
    private static List<InterimProjection> interim(GameSession session, List<JournalEntry> entries, int fromSequence,
                                                   Viewer viewer, LiveUpdateProjection update) {
        try {
            return InterimProjection.of(entries, fromSequence, viewer, update);
        } catch (RuntimeException e) {
            log.error("Game {} couldn't project the games from sequence {} for {}", session.gameBundleId(), fromSequence,
                    viewer, e);
            return List.of();
        }
    }

    private static boolean endsIn(List<JournalEntry> entries, int fromSequence) {
        return entries.subList(Math.min(fromSequence, entries.size()), entries.size()).stream()
                .anyMatch(entry -> entry instanceof JournalEntry.FactRecorded(var ignored, GameFact.GameEnded ended));
    }

    <T> T withLock(UUID gameBundleId, Supplier<T> action) {
        val lock = locks.computeIfAbsent(gameBundleId, ignored -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    public Optional<GameSession> cached(UUID gameBundleId) {
        return Optional.ofNullable(cache.get(gameBundleId));
    }
}
