package xyz.zlatanov.frakkintoasters.backend.game;

import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * It asks the engine for the journal and the view on every use, because a rollback replaces both.
 */
public final class GameSession {

    private final UUID       gameBundleId;
    private final GameEngine engine;

    // The last game each viewer was sent, and the sequence its token names: a viewer for whom nothing changed gets
    // nothing, and his token stays good.
    private final Map<Viewer, Published> published = new HashMap<>();

    record Published(GameProjection game, int sequence) {
    }

    private boolean closed;

    // the report of the ended game, and the sequence it was read at: an undo can take the ending back
    private GameReport report;
    private int        reportedAt = -1;

    // the seats' characters last written to seat_result, none since the restore
    private List<Character> recordedCharacters;

    GameSession(UUID gameBundleId, GameEngine engine) {
        this.gameBundleId = gameBundleId;
        this.engine = engine;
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

    public int sequence() {
        return engine.journal().size();
    }

    public Optional<GameReport> report() {
        if (engine.view().outcome().isEmpty()) {
            return Optional.empty();
        }
        if (reportedAt != sequence()) {
            report = GameReport.of(journal().entries()).orElse(null);
            reportedAt = sequence();
        }
        return Optional.ofNullable(report);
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

    void forgetPublished() {
        published.clear();
    }
}
