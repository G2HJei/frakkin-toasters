package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.FactRecorder;
import xyz.zlatanov.frakkintoasters.engine.journal.GameReplayer;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ChoiceMade;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.EventInjected;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.TimeAdded;
import xyz.zlatanov.frakkintoasters.engine.pass.AutoPass;
import xyz.zlatanov.frakkintoasters.engine.pass.CardsAhead;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.AnswerPass;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.OptionPass;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.event.AnytimeEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Followup.AllOf;
import xyz.zlatanov.frakkintoasters.event.Followup.None;
import xyz.zlatanov.frakkintoasters.event.Followup.OneOf;
import xyz.zlatanov.frakkintoasters.event.Followup.Single;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.ConstrainedEvent;
import xyz.zlatanov.frakkintoasters.event.character.AbilityTriggers;
import xyz.zlatanov.frakkintoasters.event.endgame.WinChecks;
import xyz.zlatanov.frakkintoasters.event.sandbox.SandboxEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.StartGameEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.engine.journal.Journal.ROOT_SCOPE;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;

public class GameEngine {

    // A seeded engine reseeds its randomness before each input, from the seed and the size of the journal, so the same
    // inputs give the same game, also after a restore. Without a seed, a restored game gets fresh randomness.
    private final Long       seed;
    private final Randomness randomness;

    // A rollback replaces these, see advance().
    private Journal journal;
    private Game    game;
    private GameOps ops;
    private Agenda  agenda;
    // where each input began in the journal, so undo goes back pause by pause
    private Deque<Integer> inputStarts = new ArrayDeque<>();
    private boolean        takesOnlyAnswers;
    // each seat's auto-pass toggles: settings, not the game's, so a rebuild keeps them
    private final Map<Integer, PassModes> passModes = new HashMap<>();
    // each seat's cards chosen ahead for the skill check under way: neither the game's nor stored, so a restore loses them
    private final Map<Integer, List<SkillCard>> cardsAhead = new HashMap<>();

    GameEngine(int playerCount, Randomness randomness, Event first) {
        this(playerCount, randomness, ObjectiveCard.KOBOL, first);
    }

    GameEngine(int playerCount, long seed, Event first) {
        this(playerCount, seed, ObjectiveCard.KOBOL, first);
    }

    GameEngine(int playerCount, Randomness randomness, ObjectiveCard objective, Event first) {
        this(playerCount, randomness, objective, GameOptions.DEFAULT, first);
    }

    GameEngine(int playerCount, long seed, ObjectiveCard objective, Event first) {
        this(playerCount, seed, objective, GameOptions.DEFAULT, first);
    }

    GameEngine(int playerCount, Randomness randomness, ObjectiveCard objective, GameOptions options, Event first) {
        this(playerCount, null, randomness, objective, options, first);
    }

    GameEngine(int playerCount, long seed, ObjectiveCard objective, GameOptions options, Event first) {
        this(playerCount, seed, Randomness.seeded(seed), objective, options, first);
    }

    private GameEngine(int playerCount, Long seed, Randomness randomness, ObjectiveCard objective, GameOptions options,
                       Event first) {
        options.problem(playerCount).ifPresent(problem -> {
            throw new InvalidActionException(problem);
        });
        this.seed = seed;
        this.randomness = randomness;
        journal = new Journal();
        reseed();
        game = Game.builder(playerCount)
                .objective(objective)
                .options(options)
                .randomness(randomness)
                .die(new Die(randomness))
                .build();
        ops = new GameOps(game, new FactRecorder(game, journal));
        agenda = new Agenda();
        agenda.push(single(first), ROOT_SCOPE);
        runToNextInput();
    }

    private GameEngine(Journal journal, Long seed) {
        this.seed = seed;
        this.randomness = seed == null ? null : Randomness.seeded(seed);
        rebuild(journal);
    }

    public static GameEngine start(int playerCount, Randomness randomness) {
        return start(playerCount, randomness, ObjectiveCard.KOBOL);
    }

    public static GameEngine start(int playerCount, Randomness randomness, ObjectiveCard objective) {
        return start(playerCount, randomness, objective, GameOptions.DEFAULT);
    }

    /**
     * @throws InvalidActionException when the options leave some player without a character to choose
     */
    public static GameEngine start(int playerCount, Randomness randomness, ObjectiveCard objective, GameOptions options) {
        return new GameEngine(playerCount, randomness, objective, options, new StartGameEvent());
    }

    public static GameEngine start(int playerCount, long seed) {
        return start(playerCount, seed, ObjectiveCard.KOBOL);
    }

    public static GameEngine start(int playerCount, long seed, ObjectiveCard objective) {
        return start(playerCount, seed, objective, GameOptions.DEFAULT);
    }

    /**
     * Starts a game whose randomness comes from the seed alone: the same seed and the same inputs give the same game,
     * also across {@link #restore(Journal, long)} and {@link #undo()}. {@code GameStarted} journals the objective and the
     * options.
     *
     * @throws InvalidActionException when the options leave some player without a character to choose
     */
    public static GameEngine start(int playerCount, long seed, ObjectiveCard objective, GameOptions options) {
        return new GameEngine(playerCount, seed, objective, options, new StartGameEvent());
    }

    /**
     * The engine gets a copy of the journal, so the two games go on independently. The facts hold every random result,
     * so the restored game needs no randomness of the original.
     */
    public static GameEngine restore(Journal journal) {
        return new GameEngine(new Journal(journal.entries()), null);
    }

    public static GameEngine restore(Journal journal, long seed) {
        return new GameEngine(new Journal(journal.entries()), seed);
    }

    /**
     * From the next input on, the engine answers a decision that has only one legal answer itself. A choice is always
     * asked: {@code one(...)} collapses a single option, so a choice of one is built only to ask. Where taking the only
     * answer would show that a player holds no card to play, the decision is a {@code SecretEvent}, which the others
     * don't see asked or taken. The pause the engine stands at stays, so turning it on after a restore changes no
     * journal.
     */
    public GameEngine takeOnlyAnswers() {
        takesOnlyAnswers = true;
        return this;
    }

    /**
     * The seat's auto-pass toggles from the next input on: the pause the engine stands at stays, so setting them on a
     * restored game changes no journal.
     */
    public GameEngine withPassModes(int seat, PassModes modes) {
        passModes.put(seat, modes);
        return this;
    }

    public PassModes passModes(int seat) {
        return passModes.getOrDefault(seat, PassModes.NONE);
    }

    /**
     * Sets the seat's toggles, and passes the pause the engine stands at if they skip it now. Like every pass of the
     * toggles it is no input, so undo goes back past it.
     */
    public void changePassModes(int seat, PassModes modes) {
        changePassModes(Map.of(seat, modes));
    }

    /**
     * Several seats' toggles at once (a sandbox's, which are one user's), in one call: a failure rolls back all of them.
     */
    public void changePassModes(Map<Integer, PassModes> bySeat) {
        advance(() -> {
            passModes.putAll(bySeat);
            // "Don't play cards into this skill check" takes back the cards chosen ahead for it
            bySeat.forEach((seat, modes) -> {
                if (modes.modeOf(PassToggles.CARDS_INTO_CHECK) == PassMode.PASS_ONCE) {
                    cardsAhead.remove(seat);
                }
            });
        }, false);
    }

    /**
     * @return what the seat may choose ahead now: his decision on the cards into the skill check under way, while
     * another input comes before it, with the cards he chose for it. Empty for who can put no card in, and for
     * who draws first ("Support the People") until he has his cards.
     */
    public Optional<CardsAhead> cardsAhead(int seat) {
        return queuedIntoCheck(seat)
                .filter(decision -> onlyAnswer(decision).isEmpty())
                .map(decision -> new CardsAhead(decision, cardsAhead.getOrDefault(seat, List.of())));
    }

    /**
     * The cards the engine puts into the skill check for the seat as it reaches his decision, chosen while the players
     * before him decide. They are judged as his answer would be now, and again then: should they no longer be legal, he
     * is asked. His decision, the end of the check and an undo drop them, and so does a "Pass once" of the cards into a
     * check, which they drop in turn: the later one stays. An empty list takes them back.
     */
    public void chooseCardsAhead(int seat, List<SkillCard> cards) {
        if (cards.isEmpty()) {
            cardsAhead.remove(seat);
            return;
        }
        val decision = queuedIntoCheck(seat)
                .orElseThrow(() -> new InvalidActionException("Player " + seat + " isn't asked for cards later in a skill check"));
        val answer = new PlayCardsIntoSkillCheckEvent(decision.playerNumber(), List.copyOf(cards));
        ProcessorRegistry.create(answer).prepare(game, answer);
        cardsAhead.put(seat, answer.skillCards());
        usePassOnceUp(seat);
    }

    // The seat's decision on the cards into the skill check under way, queued under the input pending now: the one on top
    // he answers as it is.
    private Optional<PlayerDecisionEvent<?>> queuedIntoCheck(int seat) {
        if (game.activeSkillCheck() == null || drawsFirst(seat)) {
            return Optional.empty();
        }
        return agenda.queued().stream()
                .map(Agenda.Frame::followup)
                .flatMap(followup -> followup instanceof Single(PlayerDecisionEvent<?> decision)
                        && decision.playerNumber() == seat
                        && decision.action() == PlayCardsIntoSkillCheckEvent.class
                        ? Stream.<PlayerDecisionEvent<?>>of(decision)
                        : Stream.empty())
                .findFirst();
    }

    // He is asked for a draw, or waits for the cards he picked: he may hold more cards by the time he puts some in.
    private boolean drawsFirst(int seat) {
        return game.turn().owedDraws().containsKey(seat)
                || pendingInput(seat).isPresent() && agenda.top().filter(frame -> asksToDraw(frame.followup())).isPresent();
    }

    private static boolean asksToDraw(Followup pending) {
        return switch (pending) {
            case Single(PlayerDecisionEvent<?> decision) -> decision.action() == DrawSkillCardsEvent.class
                    || decision.action() == PickDrawEvent.class;
            case Single(SimultaneousDecisionsEvent set) -> set.decisions().stream().anyMatch(decision -> asksToDraw(single(decision)));
            case OneOf oneOf -> oneOf.options().stream().anyMatch(GameEngine::asksToDraw);
            default -> false;
        };
    }

    public Optional<Long> seed() {
        return Optional.ofNullable(seed);
    }

    public EngineStatus status(int player) {
        val pendingInput = pendingInput();
        if (pendingInput.isEmpty()) {
            // runToNextInput leaves nothing pending only once the game has ended
            return EngineStatus.finished(game.outcome().orElseThrow(FrakCallTheAdmiralException::new));
        }
        val input = pendingInput.get();
        val asked = input.asks(player);
        if (asked.isPresent()) {
            return EngineStatus.waiting(asked.get());
        }
        return input.secret() ? EngineStatus.waiting() : EngineStatus.waiting(input);
    }

    public void submit(int player, Event event) {
        if (event instanceof AnytimeEvent anytime) {
            if (anytime.playerNumber() != player) {
                throw new InvalidActionException("Player " + player + " can't submit for player " + anytime.playerNumber());
            }
            runAhead(anytime);
            return;
        }
        val frame = agenda.top().orElseThrow(() -> new InvalidActionException("The game is over"));
        val decision = getDecision(player, event, frame);
        val answerEvent = event instanceof ConstrainedEvent constrained
                ? constrained.withConstraints(decision.eventConstraints())
                : event;
        val processor = ProcessorRegistry.create(answerEvent);
        processor.prepare(game, answerEvent);
        advance(() -> {
            val answersASet = takeOff(frame, player);
            run(processor, answerEvent, player, frame.parentScope(), answersASet);
        });
    }

    public void choose(int player, Followup option) {
        val frame = agenda.top().orElseThrow(() -> new InvalidActionException("The game is over"));
        if (!(frame.followup() instanceof OneOf oneOf)) {
            throw new InvalidActionException("No choice is pending");
        }
        val chooser = chooser(oneOf);
        if (player != chooser) {
            throw new InvalidActionException("Player " + chooser + " has to choose");
        }
        if (!oneOf.options().contains(option)) {
            throw new InvalidActionException("Not an option: " + option);
        }
        advance(() -> {
            journal.recordChoice(frame.parentScope(), chooser, option);
            agenda.select(option);
        });
    }

    /**
     * A pending choice keeps the options it was built with, even when the setup makes them stale. A pending decision it
     * leaves without a legal answer is skipped, see {@link #isMoot}.
     */
    public void inject(SandboxEvent event) {
        runAhead(event);
    }

    public void undo() {
        undo(null);
    }

    public void undo(Integer playerNumber) {
        undo(playerNumber, Set.of());
    }

    /**
     * Goes back input by input to the last pause that asks a player something with at least two answers, which his
     * auto-pass toggles don't pass, and leaves a trace there for the log. A secret pause is always undone: standing at
     * it would show the table that someone may play a card. A pass of the toggles is no input, so it is undone with the
     * input before it, and a "Pass once" it used stays used. The cards chosen ahead are dropped: the check they were
     * chosen for may not be under way there. The traces of added time it goes back past are left again before its own,
     * as the time stays.
     *
     * @param playerNumber the seat of whoever undoes, {@code null} without one
     * @param botSeats     the seats a bot holds now: their inputs are undone on the way to a person's, as a bot would
     *                     only answer again
     * @return how many of the journal's entries it kept, which the traces it left come after
     */
    public int undo(Integer playerNumber, Set<Integer> botSeats) {
        val entries = journal.entries();
        val starts = new ArrayList<>(inputStarts);
        for (int at = starts.size() - 1; at >= 0; at--) {
            if (inputBy(entries.get(starts.get(at))).filter(botSeats::contains).isPresent()) {
                continue;
            }
            val kept = starts.get(at);
            rebuild(new Journal(entries.subList(0, kept)));
            if (asksForAnAnswer()) {
                entries.subList(kept, entries.size()).stream()
                        .filter(TimeAdded.class::isInstance)
                        .map(TimeAdded.class::cast)
                        .forEach(journal::recordTimeAdded);
                journal.recordUndo(playerNumber);
                cardsAhead.clear();
                return kept;
            }
        }
        rebuild(new Journal(entries));
        throw new InvalidActionException("Nothing to undo");
    }

    public void revealWaitedFor(Integer playerNumber) {
        revealWaitedFor(playerNumber, Set.of());
    }

    /**
     * Leaves a trace for the log that names whom the secret pause waits for: of a set, the players who haven't answered
     * yet. It answers nothing and is no input, so an undo takes it back with the pause it was made at.
     *
     * @param playerNumber the seat of whoever reveals it, {@code null} without one
     * @param botSeats     the seats a bot holds now: beside a person's they aren't named, as before a skill check a bot
     *                     only waits for the people to answer first
     */
    public void revealWaitedFor(Integer playerNumber, Set<Integer> botSeats) {
        val input = pendingInput().orElseThrow(() -> new InvalidActionException("The game is over"));
        if (!input.secret()) {
            throw new InvalidActionException("Everyone sees whom the game waits for");
        }
        val people = input.players().stream().filter(player -> !botSeats.contains(player)).toList();
        journal.recordWaitRevealed(playerNumber, people.isEmpty() ? input.players() : people);
    }

    /**
     * Leaves a trace for the log that every seat was given more time, which only a live game's clock keeps: the engine
     * has none. It answers nothing and is no input.
     *
     * @param playerNumber the host's seat, {@code null} without one or for a vote
     */
    public void addTime(Integer playerNumber, boolean voted, int minutes) {
        if (agenda.isEmpty()) {
            throw new InvalidActionException("The game is over");
        }
        journal.recordTimeAdded(new TimeAdded(playerNumber, voted, minutes));
    }

    // The seat whose input begins at this entry: an answer's actor, a chooser, an anytime event's player. A sandbox's
    // setup has none.
    private static Optional<Integer> inputBy(JournalEntry start) {
        return switch (start) {
            case ScopeOpened opened -> Optional.of(opened.actor());
            case ChoiceMade choice -> Optional.of(choice.chooser());
            case EventInjected(AnytimeEvent anytime) -> Optional.of(anytime.playerNumber());
            default -> Optional.empty();
        };
    }

    private boolean asksForAnAnswer() {
        return pendingInput().map(input -> switch (input) {
            case AwaitingChoice choice -> choice.options().size() >= 2
                    && skippedPass(choice.player(), choice.options()).isEmpty();
            case AwaitingDecisions set -> !set.secret() && set.players().stream()
                    .map(player -> set.decisionOf(player).orElseThrow())
                    .anyMatch(this::asksForAnAnswer);
            case AwaitingDecision(var decision) -> !input.secret() && asksForAnAnswer(decision);
        }).orElse(false);
    }

    // a search that couldn't judge every class asked the player, so he had a decision to make
    private boolean asksForAnAnswer(PlayerDecisionEvent<?> decision) {
        return completeAnswers(decision)
                .map(answers -> !answers.isEmpty() && answers.only().isEmpty()
                        && skippedPass(decision, answers).isEmpty())
                .orElse(true);
    }

    // An injected setup event or an anytime event: it runs at once, ahead of the pending input, with the win checks of
    // the run loop. AgendaReplayer pushes it again from the EventInjected entry, and undo takes it back on its own.
    private void runAhead(Event event) {
        if (agenda.isEmpty()) {
            throw new InvalidActionException("The game is over");
        }
        ProcessorRegistry.create(event).prepare(game, event);
        advance(() -> {
            journal.recordInjection(event);
            agenda.push(single(event), ROOT_SCOPE);
        });
    }

    public GameView view() {
        return game;
    }

    public Journal journal() {
        return journal;
    }

    private void advance(Runnable acceptedInput) {
        advance(acceptedInput, true);
    }

    // All or nothing. Facts apply as they are recorded, so a failure rebuilds the game
    // from the journal as it stood before the input. Only a failure pays for the replay.
    // Undo goes back to where an input began; a change of the toggles is no input.
    private void advance(Runnable accepted, boolean input) {
        val entriesBefore = journal.size();
        val modesBefore = Map.copyOf(passModes);
        val aheadBefore = Map.copyOf(cardsAhead);
        reseed();
        try {
            accepted.run();
            runToNextInput();
            if (input) {
                inputStarts.addLast(entriesBefore);
            }
        } catch (RuntimeException e) {
            passModes.clear();
            passModes.putAll(modesBefore);
            cardsAhead.clear();
            cardsAhead.putAll(aheadBefore);
            rebuild(new Journal(journal.entries().subList(0, entriesBefore)));
            throw e instanceof FrakCallTheAdmiralException bug
                    ? bug
                    : new FrakCallTheAdmiralException("Rolled back: " + e.getMessage(), e);
        }
    }

    // The same seed and journal size give the same random results, however the engine got there.
    private void reseed() {
        if (seed == null) {
            return;
        }
        var mixed = seed + journal.playedSize() * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        randomness.reseed(mixed ^ (mixed >>> 31));
    }

    private void rebuild(Journal journal) {
        val rebuiltGame = seed == null ? GameReplayer.replay(journal) : GameReplayer.replay(journal, randomness);
        val replay = AgendaReplayer.replayWithInputs(journal);
        this.journal = journal;
        game = rebuiltGame;
        ops = new GameOps(game, new FactRecorder(game, journal));
        agenda = replay.agenda();
        inputStarts = new ArrayDeque<>(replay.inputStarts());
    }

    private PlayerDecisionEvent<?> getDecision(int player, Event event, Agenda.Frame frame) {
        val decision = switch (frame.followup()) {
            case Single(PlayerDecisionEvent<?> asked) when asked.playerNumber() == player -> asked;
            case Single(PlayerDecisionEvent<?> asked) ->
                    throw new InvalidActionException("Player " + asked.playerNumber() + " has to decide");
            case Single(SimultaneousDecisionsEvent set) -> Agenda.decisionOf(set, player)
                    .orElseThrow(() -> new InvalidActionException("No decision of player " + player + " is pending"));
            default -> throw new InvalidActionException("No decision is pending");
        };
        if (event instanceof SandboxEvent) {
            throw new InvalidActionException("A setup event is injected, not submitted");
        }
        if (!decision.action().isInstance(event)) {
            throw new InvalidActionException("The decision needs a " + decision.action().getSimpleName());
        }
        if (event instanceof PlayerEvent playerEvent && playerEvent.playerNumber() != player) {
            throw new InvalidActionException("Player " + player + " can't submit for player " + playerEvent.playerNumber());
        }
        return decision;
    }

    private void runToNextInput() {
        while (!agenda.isEmpty()) {
            val frame = agenda.top().orElseThrow();
            switch (frame.followup()) {
                case Single(PlayerDecisionEvent<?> decision) when isMoot(decision, frame) -> skip(decision, frame);
                case Single(PlayerDecisionEvent<?> decision) -> {
                    requireCarriesConstraints(decision);
                    val ahead = cardsAheadFor(decision);
                    val only = takesOnlyAnswers ? onlyAnswer(decision) : Optional.<Event>empty();
                    if (only.isPresent()) {
                        takeOnlyAnswer(decision, only.get(), frame);
                    } else if (ahead.isPresent()) {
                        takeCardsAhead(decision, ahead.get(), frame);
                    } else {
                        val pass = skippedPass(decision);
                        if (pass.isEmpty()) {
                            return;
                        }
                        takeAutoPass(decision, pass.get(), frame);
                    }
                }
                case Single(SimultaneousDecisionsEvent set) -> {
                    requireOneSecrecy(set);
                    set.decisions().forEach(GameEngine::requireCarriesConstraints);
                    val moot = mootOf(set, frame);
                    if (moot.isPresent()) {
                        skip(moot.get(), frame);
                        continue;
                    }
                    val only = takesOnlyAnswers ? onlyAnswer(set) : Optional.<Map.Entry<PlayerDecisionEvent<?>, Event>>empty();
                    if (only.isPresent()) {
                        takeOnlyAnswer(only.get().getKey(), only.get().getValue(), frame);
                    } else {
                        val pass = skippedPass(set);
                        if (pass.isEmpty()) {
                            return;
                        }
                        takeAutoPass(pass.get().getKey(), pass.get().getValue(), frame);
                    }
                }
                case Single(Event event) -> runQueued(event, frame.parentScope());
                case OneOf oneOf -> {
                    val chooser = chooser(oneOf); // fails now, not when someone asks for the status
                    val pass = skippedPass(chooser, oneOf.options());
                    if (pass.isEmpty()) {
                        return;
                    }
                    chooseAutoPass(chooser, pass.get(), frame);
                }
                default -> throw new FrakCallTheAdmiralException("The agenda holds only events and choices");
            }
        }
        // Only the end of the game empties the agenda, every turn queues the next one.
        if (game.outcome().isEmpty()) {
            throw new FrakCallTheAdmiralException("Nothing is left to run, but the game goes on");
        }
    }

    // A processor put a queued event there, so if it doesn't run, that's a bug.
    private void runQueued(Event event, int parentScope) {
        val processor = ProcessorRegistry.create(event);
        try {
            processor.prepareQueued(game, event);
        } catch (InvalidActionException e) {
            throw new FrakCallTheAdmiralException("The queued " + event + " is invalid", e);
        }
        agenda.take();
        run(processor, event, ScopeActor.ofQueued(game, event), parentScope);
    }

    /**
     * Nobody can answer the decision any more, so the game would wait for it forever: its player was eliminated since
     * (a queued event of his does nothing either, rule 15.4.1.1), or a sandbox's setup took its answers away, e.g. a
     * Crossroads phase begun while a player puts a token on an ally, whose Trial takes the tokens and the allies. Any
     * other decision without an answer is a bug, and stays.
     */
    private boolean isMoot(PlayerDecisionEvent<?> decision, Agenda.Frame frame) {
        return game.player(decision.playerNumber()).eliminated()
                || journal.setUpSince(frame.parentScope())
                && completeAnswers(decision).filter(LegalAnswers::isEmpty).isPresent();
    }

    // Of the decision each player answers now, as for the only answers.
    private Optional<PlayerDecisionEvent<?>> mootOf(SimultaneousDecisionsEvent set, Agenda.Frame frame) {
        return new AwaitingDecisions(set.decisions()).players().stream()
                .<PlayerDecisionEvent<?>>map(player -> Agenda.decisionOf(set, player).orElseThrow())
                .filter(decision -> isMoot(decision, frame))
                .findFirst();
    }

    // Its scope holds the decision itself and nothing else, which tells AgendaReplayer that nobody answered it.
    private void skip(PlayerDecisionEvent<?> decision, Agenda.Frame frame) {
        takeOff(frame, decision.playerNumber());
        journal.openScope(decision, decision.playerNumber(), frame.parentScope());
        journal.closeScope(NONE);
    }

    // A search that couldn't judge a class may have missed an answer, so the player is asked.
    private Optional<Event> onlyAnswer(PlayerDecisionEvent<?> decision) {
        return completeAnswers(decision).flatMap(LegalAnswers::only);
    }

    // Of the decision each player answers now: his later ones wait for it.
    private Optional<Map.Entry<PlayerDecisionEvent<?>, Event>> onlyAnswer(SimultaneousDecisionsEvent set) {
        return new AwaitingDecisions(set.decisions()).players().stream()
                .map(player -> Agenda.decisionOf(set, player).orElseThrow())
                .flatMap(decision -> onlyAnswer(decision)
                        .<Map.Entry<PlayerDecisionEvent<?>, Event>>map(answer -> Map.entry(decision, answer))
                        .stream())
                .findFirst();
    }

    private Optional<LegalAnswers> completeAnswers(PlayerDecisionEvent<?> decision) {
        return LegalAnswers.complete(game, decision);
    }

    // As submit() runs an answer, but it isn't an input of its own: AgendaReplayer skips it, so undo goes back past it.
    private void takeOnlyAnswer(PlayerDecisionEvent<?> decision, Event answer, Agenda.Frame frame) {
        val processor = ProcessorRegistry.create(answer);
        try {
            processor.prepare(game, answer);
        } catch (InvalidActionException e) {
            throw new FrakCallTheAdmiralException("The only answer " + answer + " is invalid", e);
        }
        journal.recordOnlyAnswer(frame.parentScope());
        val answersASet = takeOff(frame, decision.playerNumber());
        run(processor, answer, decision.playerNumber(), frame.parentScope(), answersASet);
    }

    // The pass the player's toggles send: empty without one, or where the search couldn't judge every class.
    private Optional<PassOffer> skippedPass(PlayerDecisionEvent<?> decision) {
        if (passModes(decision.playerNumber()).isEmpty()) {
            return Optional.empty();
        }
        return completeAnswers(decision).flatMap(answers -> skippedPass(decision, answers));
    }

    private Optional<PassOffer> skippedPass(PlayerDecisionEvent<?> decision, LegalAnswers answers) {
        val modes = passModes(decision.playerNumber());
        if (modes.isEmpty()) {
            return Optional.empty();
        }
        return AutoPass.tiebreak(game, decision, answers, modes)
                .or(() -> AutoPass.offer(game, decision, answers, topic()).filter(offer -> AutoPass.skips(modes, offer)));
    }

    // Of the decision each player answers now, as for the only answers.
    private Optional<Map.Entry<PlayerDecisionEvent<?>, PassOffer>> skippedPass(SimultaneousDecisionsEvent set) {
        return new AwaitingDecisions(set.decisions()).players().stream()
                .map(player -> Agenda.decisionOf(set, player).orElseThrow())
                .flatMap(decision -> skippedPass(decision)
                        .<Map.Entry<PlayerDecisionEvent<?>, PassOffer>>map(pass -> Map.entry(decision, pass))
                        .stream())
                .findFirst();
    }

    private Optional<PassOffer> skippedPass(int chooser, Collection<Followup> options) {
        val modes = passModes(chooser);
        if (modes.isEmpty()) {
            return Optional.empty();
        }
        val offered = List.copyOf(options);
        return AutoPass.tiebreak(game, chooser, offered, modes)
                .or(() -> AutoPass.offer(game, chooser, offered, this::completeAnswers, topic())
                        .filter(offer -> AutoPass.skips(modes, offer)));
    }

    private Event topic() {
        return pendingScope().map(ScopeOpened::event).orElse(null);
    }

    // As takeOnlyAnswer(), under its own mark, and a "Pass once" that sent it asks again.
    private void takeAutoPass(PlayerDecisionEvent<?> decision, PassOffer pass, Agenda.Frame frame) {
        if (!(pass instanceof AnswerPass(var answer, var ignored))) {
            throw new FrakCallTheAdmiralException("A decision is passed with an answer, not " + pass);
        }
        val processor = ProcessorRegistry.create(answer);
        try {
            processor.prepare(game, answer);
        } catch (InvalidActionException e) {
            throw new FrakCallTheAdmiralException("The pass " + answer + " is invalid", e);
        }
        if (decision.action() == PlayCardsIntoSkillCheckEvent.class) {
            usePassOnceUp(decision.playerNumber());
        }
        journal.recordAutoPass(frame.parentScope());
        val answersASet = takeOff(frame, decision.playerNumber());
        run(processor, answer, decision.playerNumber(), frame.parentScope(), answersASet);
    }

    // As choose() does, under the mark that it is no input.
    private void chooseAutoPass(int chooser, PassOffer pass, Agenda.Frame frame) {
        if (!(pass instanceof OptionPass(var option, var ignored))) {
            throw new FrakCallTheAdmiralException("A choice is passed with an option, not " + pass);
        }
        journal.recordAutoPass(frame.parentScope());
        journal.recordChoice(frame.parentScope(), chooser, option);
        agenda.select(option);
    }

    private void usePassOnceUp(int seat) {
        passModes.computeIfPresent(seat, (ignored, modes) -> modes.usedUp());
    }

    private record PreparedAnswer(EventProcessor<?> processor, Event answer) {
    }

    // The cards chosen ahead for the decision, which it uses up: none where they are no longer a legal answer.
    private Optional<PreparedAnswer> cardsAheadFor(PlayerDecisionEvent<?> decision) {
        if (decision.action() != PlayCardsIntoSkillCheckEvent.class) {
            return Optional.empty();
        }
        val cards = cardsAhead.remove(decision.playerNumber());
        if (cards == null) {
            return Optional.empty();
        }
        val answer = new PlayCardsIntoSkillCheckEvent(decision.playerNumber(), cards);
        val processor = ProcessorRegistry.create(answer);
        try {
            processor.prepare(game, answer);
        } catch (InvalidActionException e) {
            return Optional.empty();
        }
        return Optional.of(new PreparedAnswer(processor, answer));
    }

    // The player's answer as an auto-pass is, under its mark: no input, and the log shows it as his own.
    private void takeCardsAhead(PlayerDecisionEvent<?> decision, PreparedAnswer ahead, Agenda.Frame frame) {
        journal.recordAutoPass(frame.parentScope());
        val answersASet = takeOff(frame, decision.playerNumber());
        run(ahead.processor(), ahead.answer(), decision.playerNumber(), frame.parentScope(), answersASet);
    }

    // The answer's decision leaves the agenda: the whole frame, or the player's first decision of a set.
    private boolean takeOff(Agenda.Frame frame, int player) {
        if (frame.followup() instanceof Single(SimultaneousDecisionsEvent ignored)) {
            agenda.answer(player);
            return true;
        }
        agenda.take();
        return false;
    }

    private void run(EventProcessor<?> processor, Event event, int actor, int parentScope) {
        run(processor, event, actor, parentScope, false);
    }

    private void run(EventProcessor<?> processor, Event event, int actor, int parentScope, boolean answersASet) {
        val scope = journal.openScope(event, actor, parentScope);
        val checking = game.activeSkillCheck() != null;
        val queued = processor.run(ops);
        if (checking && game.activeSkillCheck() == null) {
            // one that passed nothing, e.g. in a check decided before anyone was asked, doesn't pass the next check
            passModes.replaceAll((seat, modes) -> modes.usedUp());
            cardsAhead.clear(); // of a player the check never asked
        }
        // A win runs before what the event queued, then the abilities it triggered ("Memento"). The journal records
        // them all, so restore never runs the checks.
        val followup = allOf(WinChecks.check(game), AbilityTriggers.check(game), queued);
        if (answersASet && !NONE.equals(followup)) {
            // The others answer the set whether they saw this answer or not, so it may change only what is its player's own.
            throw new FrakCallTheAdmiralException("An answer to a set of decisions queues " + followup);
        }
        journal.closeScope(followup);
        agenda.push(followup, scope);
        if (game.outcome().isPresent()) {
            agenda.clear(); // AgendaReplayer does the same at the scope that ended the game
        }
    }

    public Optional<JournalEntry.ScopeOpened> pendingScope() {
        return agenda.top().flatMap(frame -> journal.scope(frame.parentScope()));
    }

    public Optional<PendingInput> pendingInput() {
        return agenda.top().map(frame -> switch (frame.followup()) {
            case Single(PlayerDecisionEvent<?> decision) -> new AwaitingDecision(decision);
            case Single(SimultaneousDecisionsEvent set) -> new AwaitingDecisions(set.decisions());
            case OneOf oneOf -> new AwaitingChoice(chooser(oneOf), oneOf.options());
            default -> throw new FrakCallTheAdmiralException("The game stopped in the middle of a run");
        });
    }

    public Optional<PendingInput> pendingInput(int player) {
        return pendingInput().flatMap(input -> input.asks(player));
    }

    // A PlayerEvent names the acting player, so the options name the chooser, if anyone; otherwise it is the current
    // player's choice.
    private int chooser(OneOf oneOf) {
        val players = playersIn(oneOf).distinct().toList();
        if (players.size() > 1) {
            throw new FrakCallTheAdmiralException("The options of " + oneOf + " name players " + players);
        }
        return players.isEmpty() ? game.decidingPlayerNumber() : players.getFirst();
    }

    private static Stream<Integer> playersIn(Followup followup) {
        return switch (followup) {
            case None ignored -> Stream.empty();
            case Single(PlayerEvent event) -> Stream.of(event.playerNumber());
            case Single ignored -> Stream.empty();
            case AllOf all -> all.followups().stream().flatMap(GameEngine::playersIn);
            case OneOf oneOf -> oneOf.options().stream().flatMap(GameEngine::playersIn);
        };
    }

    // Only its own player sees a secret decision asked, and everyone an open one, so a set can't show both.
    private static void requireOneSecrecy(SimultaneousDecisionsEvent set) {
        if (set.decisions().stream().map(PendingInput::isSecret).distinct().count() > 1) {
            throw new FrakCallTheAdmiralException("Secret and open decisions in " + set);
        }
    }

    // submit() copies the constraints onto the answer, so an answer that can't carry them would drop them.
    private static void requireCarriesConstraints(PlayerDecisionEvent<?> decision) {
        val action = decision.action();
        if (!decision.eventConstraints().isEmpty() && !ConstrainedEvent.class.isAssignableFrom(action)) {
            throw new FrakCallTheAdmiralException(action.getSimpleName() + " can't carry the constraints of " + decision);
        }
    }
}
