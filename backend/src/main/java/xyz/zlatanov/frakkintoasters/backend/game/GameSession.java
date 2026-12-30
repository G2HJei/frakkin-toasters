package xyz.zlatanov.frakkintoasters.backend.game;

import lombok.extern.slf4j.Slf4j;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.GameTally;
import xyz.zlatanov.frakkintoasters.projection.SeatHolders;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * It asks the engine for the journal and the view on every use, because a rollback replaces both.
 */
@Slf4j
public final class GameSession {

    private final UUID       gameBundleId;
    private final GameEngine engine;

    // when each entry of the journal was stored, by its index: null for one stored before the times were
    private final List<Instant> times;

    // The last game each viewer was sent, and the sequence its token names: a viewer for whom nothing changed gets
    // nothing, and his token stays good.
    private final Map<Viewer, Published> published = new HashMap<>();

    record Published(GameProjection game, int sequence) {
    }

    // the sequence the open set of decisions under way was asked at, while nothing but answers to it came since
    private Integer openSetSince;

    private boolean closed;

    // the report of the ended game, and the sequence it was read at: an undo can take the ending back
    private GameReport report;
    private int        reportedAt = -1;

    // the seats' characters last written to seat_result, none since the restore
    private List<Character> recordedCharacters;

    // its user's auto-pass toggles are every seat's, and it leaves memory once nobody has it open
    private boolean sandbox;

    // who chose each seat's cards ahead for a skill check (GameEngine.chooseCardsAhead): not the seat's next holder
    private final Map<Integer, UUID> cardsAheadBy = new HashMap<>();

    // a live game's: none for the others
    private SeatClock clock;

    private static final AtomicLong EPOCHS = new AtomicLong();

    // A new one at the restore and whenever an undo replaces stored entries: a bot's memory of another epoch may hold
    // entries the journal no longer has.
    private long epoch = EPOCHS.incrementAndGet();

    GameSession(UUID gameBundleId, GameEngine engine, List<Instant> times) {
        this.gameBundleId = gameBundleId;
        this.engine = engine;
        this.times = new ArrayList<>(times);
    }

    public UUID gameBundleId() {
        return gameBundleId;
    }

    public GameEngine engine() {
        return engine;
    }

    public Journal journal() {
        return engine.journal();
    }

    public GameView view() {
        return engine.view();
    }

    public long epoch() {
        return epoch;
    }

    public int sequence() {
        return engine.journal().size();
    }

    GamePoint at() {
        return new GamePoint(sequence(), epoch);
    }

    public List<Instant> times() {
        return Collections.unmodifiableList(times);
    }

    /**
     * The journal's entries from the index {@code from} on were stored at {@code at}: those an undo took away are gone.
     */
    void stored(int from, Instant at) {
        if (from < times.size()) {
            epoch = EPOCHS.incrementAndGet();
        }
        times.subList(Math.min(from, times.size()), times.size()).clear();
        while (times.size() < from) {
            times.add(null);
        }
        while (times.size() < sequence()) {
            times.add(at);
        }
    }

    boolean sandbox() {
        return sandbox;
    }

    void sandbox(boolean sandbox) {
        this.sandbox = sandbox;
    }

    Map<Integer, UUID> cardsAheadBy() {
        return Map.copyOf(cardsAheadBy);
    }

    // null when nobody holds cards ahead for the seat
    void cardsAheadBy(int seat, UUID userId) {
        if (userId == null) {
            cardsAheadBy.remove(seat);
        } else {
            cardsAheadBy.put(seat, userId);
        }
    }

    Optional<SeatClock> clock() {
        return Optional.ofNullable(clock);
    }

    void clock(SeatClock clock) {
        this.clock = clock;
    }

    public Optional<GameReport> report() {
        if (engine.view().outcome().isEmpty()) {
            return Optional.empty();
        }
        if (reportedAt != sequence()) {
            tally(SeatHolders.UNKNOWN);
        }
        return Optional.ofNullable(report);
    }

    /**
     * What the ended game adds to the statistics, read in one walk over the journal with its report, which is kept. A fault
     * in reading them never keeps the game from ending: it has neither then.
     */
    Optional<GameTally> tally(SeatHolders holders) {
        Optional<GameTally> tally = Optional.empty();
        try {
            tally = GameTally.of(journal().entries(), holders);
        } catch (RuntimeException e) {
            log.error("The report of game {} couldn't be read", gameBundleId, e);
        }
        report = tally.map(GameTally::report).orElse(null);
        reportedAt = sequence();
        return tally;
    }

    public boolean closed() {
        return closed;
    }

    void close() {
        closed = true;
    }

    List<Character> recordedCharacters() {
        return recordedCharacters;
    }

    void recordedCharacters(List<Character> characters) {
        recordedCharacters = characters;
    }

    void publish(Viewer viewer, GameProjection game) {
        published.put(viewer, new Published(game, sequence()));
    }

    Optional<Published> published(Viewer viewer) {
        return Optional.ofNullable(published.get(viewer));
    }

    Optional<Integer> openSetSince() {
        return Optional.ofNullable(openSetSince);
    }

    void openSetSince(Integer sequence) {
        openSetSince = sequence;
    }

    void forgetPublished() {
        published.clear();
    }
}
