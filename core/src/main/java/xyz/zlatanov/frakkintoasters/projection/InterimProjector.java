package xyz.zlatanov.frakkintoasters.projection;

import lombok.RequiredArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.FactApplier;
import xyz.zlatanov.frakkintoasters.engine.journal.GameReplayer;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Cuts an update where the log begins another line: at the end of each entry the viewer sees, and inside one between
 * two changes of the board the log tells apart. Nowhere else: in the middle of an entry the state may be one the
 * projection can't show, e.g. a skill check whose target isn't chosen yet. An entry the viewer doesn't see makes no
 * cut, or the cut would tell of it: what it changed shows with the next entry he sees.
 */
@RequiredArgsConstructor
final class InterimProjector {

    private static final RecordComponent[]           SECTIONS = GameProjection.class.getRecordComponents();
    private static final Constructor<GameProjection> GAME     = constructor();

    private final List<JournalEntry> journal;
    private final int                from;
    private final Viewer             viewer;

    /**
     * @param at the index of the first entry of the journal after it
     */
    private record Cut(int at, int entry, int facts) {
    }

    List<InterimProjection> project(LiveUpdateProjection update) {
        val cuts = cuts(update);
        if (from == 0 || cuts.size() < 2) {
            return List.of(); // the game starts with the update, or goes through it in one step
        }
        val game = GameReplayer.replay(new Journal(journal.subList(0, from)));
        val interim = new ArrayList<InterimProjection>();
        var before = GameProjection.withoutOffers(game, viewer);
        int at = from;
        for (val cut : cuts.subList(0, cuts.size() - 1)) {
            for (; at < cut.at(); at++) {
                if (journal.get(at) instanceof FactRecorded(int ignored, Fact fact)) {
                    FactApplier.apply(game, fact);
                }
            }
            val after = GameProjection.withoutOffers(game, viewer);
            val changed = changed(before, after);
            if (!changed.isEmpty()) {
                interim.add(new InterimProjection(cut.entry(), cut.facts(), changed, only(changed, after)));
            }
            before = after;
        }
        return List.copyOf(interim);
    }

    private List<Cut> cuts(LiveUpdateProjection update) {
        val entryOf = entryOf(update);
        val cuts = new ArrayList<Cut>();
        Fact change = null;
        int facts = 0;
        for (int i = from; i < journal.size(); i++) {
            switch (journal.get(i)) {
                case FactRecorded(int scopeId, Fact fact) when entryOf.containsKey(scopeId) -> {
                    val next = boardChange(fact);
                    if (next != null) {
                        if (change != null && !change.equals(next)) {
                            cuts.add(new Cut(i, entryOf.get(scopeId), facts));
                        }
                        change = next;
                    }
                    facts++;
                }
                case ScopeClosed closed -> {
                    if (entryOf.containsKey(closed.scopeId())) {
                        cuts.add(new Cut(i + 1, entryOf.get(closed.scopeId()), facts));
                    }
                    change = null;
                    facts = 0;
                }
                default -> {
                }
            }
        }
        return cuts;
    }

    private static Map<Integer, Integer> entryOf(LiveUpdateProjection update) {
        val entryOf = new HashMap<Integer, Integer>();
        for (int i = 0; i < update.entries().size(); i++) {
            if (update.entries().get(i) instanceof ScopeLog scope) {
                entryOf.put(scope.scopeId(), i);
            }
        }
        return entryOf;
    }

    // Two changes the log tells on one line are equal here: ships that move between the same places, one resource
    // twice. Null for a fact that changes nothing on the boards.
    private static Fact boardChange(Fact fact) {
        return switch (fact) {
            case ShipFact.ShipMoved f -> new ShipFact.ShipMoved(0, f.from(), f.to(), f.location());
            case BoardFact.ResourceDecreased f -> new BoardFact.ResourceDecreased(f.resource(), 0);
            case BoardFact.ResourceIncreased f -> new BoardFact.ResourceIncreased(f.resource(), 0);
            case BoardFact f -> f;
            case PlayerFact.CharacterMoved f -> f;
            case NewCapricaFact.ShipPrepared ignored -> new NewCapricaFact.ShipPrepared(0);
            case NewCapricaFact.OccupationForcePlaced f -> f;
            case NewCapricaFact.OccupationForceMoved f -> f;
            case NewCapricaFact.OccupationForceLeft f -> f;
            case NewCapricaFact.OccupationForceDestroyed f -> f;
            default -> null;
        };
    }

    private static List<String> changed(GameProjection before, GameProjection after) {
        return Arrays.stream(SECTIONS)
                .filter(section -> !Objects.equals(value(section, before), value(section, after)))
                .map(RecordComponent::getName)
                .toList();
    }

    private static GameProjection only(List<String> changed, GameProjection game) {
        val values = Arrays.stream(SECTIONS)
                .map(section -> changed.contains(section.getName()) ? value(section, game) : empty(section.getType()))
                .toArray();
        try {
            return GAME.newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object empty(Class<?> type) {
        if (type == int.class) {
            return 0;
        }
        return type == List.class ? List.of() : null;
    }

    private static Object value(RecordComponent section, GameProjection game) {
        try {
            return section.getAccessor().invoke(game);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Constructor<GameProjection> constructor() {
        try {
            return GameProjection.class.getDeclaredConstructor(
                    Arrays.stream(SECTIONS).map(RecordComponent::getType).toArray(Class<?>[]::new));
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
