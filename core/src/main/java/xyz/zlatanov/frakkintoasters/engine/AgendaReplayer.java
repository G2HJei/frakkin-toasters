package xyz.zlatanov.frakkintoasters.engine;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.AutoPassed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ChoiceMade;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.EventInjected;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.OnlyAnswerTaken;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeClosed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.TimeAdded;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.WaitRevealed;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact.GameEnded;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup.OneOf;
import xyz.zlatanov.frakkintoasters.event.Followup.Single;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Supplier;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.engine.journal.Journal.ROOT_SCOPE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

/**
 * Of the facts only the end of the game matters here: {@link xyz.zlatanov.frakkintoasters.engine.journal.GameReplayer}
 * applies them.
 */
@NoArgsConstructor(access = PRIVATE)
public final class AgendaReplayer {

    public record Replay(Agenda agenda, List<Integer> inputStarts) {
    }

    /**
     * An input the game stood at, and what the journal goes on with there.
     *
     * @param index    of the entry it goes on with
     * @param answerer who answers it: {@code null} where a trace or an event that runs ahead of it comes first
     * @param byEngine whether the engine answered for him: it didn't pause then, unless a change of his toggles at the
     *                 pause made it answer
     */
    public record Pause(int index, List<Integer> asked, Integer answerer, boolean byEngine) {
    }

    private record Stop(int index, Agenda.Frame frame, Integer answerer, boolean byEngine) {
    }

    private final Agenda        agenda      = new Agenda();
    private final List<Integer> inputStarts = new ArrayList<>();
    private final List<Stop>    stops       = new ArrayList<>();
    private       int           openScope   = ROOT_SCOPE;
    private       int           lastScope   = ROOT_SCOPE;
    private       boolean       ended;
    // the OnlyAnswerTaken or AutoPassed that says the engine answers the pending input: the scope that opens next, or
    // the choice made next, is that answer and no input
    private       JournalEntry  taken;

    public static Agenda replay(Journal journal) {
        return replayWithInputs(journal).agenda();
    }

    public static Replay replayWithInputs(Journal journal) {
        val replayer = walk(journal);
        return new Replay(replayer.agenda, List.copyOf(replayer.inputStarts));
    }

    public static List<Pause> pauses(Journal journal) {
        val stops = walk(journal).stops;
        // only the game knows whom a choice asks, so the journal tells once he chooses
        val choosers = new IdentityHashMap<Agenda.Frame, List<Integer>>();
        stops.stream().filter(stop -> stop.answerer() != null)
                .forEach(stop -> choosers.put(stop.frame(), List.of(stop.answerer())));
        return stops.stream()
                .map(stop -> new Pause(stop.index(), switch (stop.frame().followup()) {
                    case Single(PlayerDecisionEvent<?> decision) -> List.of(decision.playerNumber());
                    case Single(SimultaneousDecisionsEvent set) -> new AwaitingDecisions(set.decisions()).players();
                    default -> choosers.getOrDefault(stop.frame(), List.of());
                }, stop.answerer(), stop.byEngine()))
                .toList();
    }

    private static AgendaReplayer walk(Journal journal) {
        val replayer = new AgendaReplayer();
        val entries = journal.entries();
        for (int index = 0; index < entries.size(); index++) {
            switch (entries.get(index)) {
                case ScopeOpened opened -> replayer.open(opened, index);
                case FactRecorded(int ignoredScope, GameEnded ignoredFact) -> replayer.ended = true;
                case FactRecorded ignored -> {
                }
                case ScopeClosed closed -> replayer.close(closed);
                case ChoiceMade choice -> replayer.select(choice, index);
                case EventInjected injected -> replayer.inject(injected, index);
                case OnlyAnswerTaken taken -> replayer.takeOnlyAnswer(taken);
                case AutoPassed passed -> replayer.autoPass(passed);
                case Undone undone -> replayer.trace(undone, index);
                case WaitRevealed revealed -> replayer.trace(revealed, index);
                case TimeAdded added -> replayer.trace(added, index);
            }
        }
        replayer.requirePaused();
        return replayer;
    }

    private void answered(int index, Agenda.Frame frame, int answerer) {
        if (taken == null) {
            inputStarts.add(index);
        }
        // the engine's answer begins with its mark
        stops.add(new Stop(taken == null ? index : index - 1, frame, answerer, taken != null));
    }

    private void interrupted(int index) {
        agenda.top().ifPresent(frame -> stops.add(new Stop(index, frame, null, false)));
    }

    private void open(ScopeOpened opened, int index) {
        require(openScope == ROOT_SCOPE, () -> "Scope " + opened.scopeId() + " opens inside scope " + openScope);
        require(!ended, () -> opened + " runs after the game ended");
        if (lastScope == ROOT_SCOPE) {
            require(opened.parentId() == ROOT_SCOPE, () -> "The first event has a parent: " + opened);
        } else {
            val frame = agenda.top().orElseThrow(() -> new IllegalArgumentException("Nothing was pending for " + opened));
            require(frame.parentScope() == opened.parentId() && runs(frame, opened),
                    () -> opened + " doesn't run " + frame);
            if (isDecision(frame) && !skips(opened)) {
                answered(index, frame, opened.actor());
            }
            if (frame.followup() instanceof Single(SimultaneousDecisionsEvent ignored)) {
                agenda.answer(opened.actor());
            } else {
                agenda.take();
            }
            taken = null;
        }
        openScope = lastScope = opened.scopeId();
    }

    // An answer to a set answers its actor's first decision in it.
    private static boolean runs(Agenda.Frame frame, ScopeOpened opened) {
        val event = opened.event();
        return switch (frame.followup()) {
            case Single(PlayerDecisionEvent<?> decision) -> answersOrSkips(event, decision);
            case Single(SimultaneousDecisionsEvent set) -> Agenda.decisionOf(set, opened.actor())
                    .filter(decision -> answersOrSkips(event, decision))
                    .isPresent();
            case Single(Event queued) -> queued.equals(event);
            default -> false;
        };
    }

    private static boolean answersOrSkips(Event event, PlayerDecisionEvent<?> decision) {
        return decision.action().isInstance(event) || decision.equals(event);
    }

    // The engine skipped a decision nobody could answer any more, so its scope is no input.
    private static boolean skips(ScopeOpened opened) {
        return opened.event() instanceof PlayerDecisionEvent<?>;
    }

    private static boolean isDecision(Agenda.Frame frame) {
        return switch (frame.followup()) {
            case Single(PlayerDecisionEvent<?> ignored) -> true;
            case Single(SimultaneousDecisionsEvent ignored) -> true;
            default -> false;
        };
    }

    private void close(ScopeClosed closed) {
        require(closed.scopeId() == openScope,
                () -> "Scope " + closed.scopeId() + " closes, but " + openScope + " is open");
        agenda.push(closed.followup(), closed.scopeId());
        if (ended) {
            agenda.clear(); // as the run loop does after the event that ended the game
        }
        openScope = ROOT_SCOPE;
    }

    private void select(ChoiceMade choice, int index) {
        require(openScope == ROOT_SCOPE, () -> choice + " is made inside scope " + openScope);
        require(!(taken instanceof OnlyAnswerTaken), () -> choice + " is made instead of the only answer");
        val frame = agenda.top().orElse(null);
        require(frame != null
                        && frame.followup() instanceof OneOf oneOf
                        && frame.parentScope() == choice.scopeId()
                        && oneOf.options().contains(choice.option()),
                () -> choice + " doesn't answer " + frame);
        answered(index, frame, choice.chooser());
        taken = null;
        agenda.select(choice.option());
    }

    // The engine pushes an injected event on top of the pending input, under the root.
    private void inject(EventInjected injected, int index) {
        require(openScope == ROOT_SCOPE, () -> injected + " is injected inside scope " + openScope);
        require(!ended, () -> injected + " is injected after the game ended");
        require(lastScope != ROOT_SCOPE, () -> injected + " is injected before the game started");
        require(taken == null, () -> injected + " is injected instead of the engine's answer");
        inputStarts.add(index);
        interrupted(index);
        agenda.push(single(injected.event()), ROOT_SCOPE);
    }

    // The scope of the answer follows: it opens on the decision as a player's answer does.
    private void takeOnlyAnswer(OnlyAnswerTaken onlyAnswer) {
        require(openScope == ROOT_SCOPE && taken == null, () -> onlyAnswer + " is taken inside scope " + openScope);
        val frame = agenda.top().orElse(null);
        require(frame != null && isDecision(frame) && frame.parentScope() == onlyAnswer.scopeId(),
                () -> onlyAnswer + " doesn't answer " + frame);
        taken = onlyAnswer;
    }

    // The pass follows: the scope of a decision's answer, or the choice of an option.
    private void autoPass(AutoPassed passed) {
        require(openScope == ROOT_SCOPE && taken == null, () -> passed + " is taken inside scope " + openScope);
        val frame = agenda.top().orElse(null);
        require(frame != null && (isDecision(frame) || frame.followup() instanceof OneOf)
                        && frame.parentScope() == passed.scopeId(),
                () -> passed + " doesn't answer " + frame);
        taken = passed;
    }

    // An undo stops at a pause, a reveal and added time come at one, so each leaves its trace between events.
    private void trace(JournalEntry trace, int index) {
        require(openScope == ROOT_SCOPE && taken == null, () -> trace + " is left inside scope " + openScope);
        require(lastScope != ROOT_SCOPE, () -> trace + " is left before the game started");
        interrupted(index);
    }

    private void requirePaused() {
        require(openScope == ROOT_SCOPE, () -> "The journal ends inside scope " + openScope);
        require(taken == null, () -> "The journal ends before the engine's answer ran: " + taken);
        require(ended || !agenda.isEmpty(), () -> "Nothing is left to run, but the game goes on"); // as in the run loop
        agenda.top()
                .filter(frame -> frame.followup() instanceof Single && !isDecision(frame))
                .ifPresent(frame -> {
                    throw new IllegalArgumentException("The journal ends before " + frame + " ran");
                });
    }

    // A replay checks every entry of a journal: the message is only built for the one that fails.
    private static void require(boolean condition, Supplier<String> message) {
        if (!condition) {
            throw new IllegalArgumentException(message.get());
        }
    }
}
