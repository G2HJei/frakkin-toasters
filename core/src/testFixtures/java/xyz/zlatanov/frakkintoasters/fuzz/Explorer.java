package xyz.zlatanov.frakkintoasters.fuzz;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.ScriptedTurns.Input;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.fuzz.Repro.Expectation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Tries every answer of a pause, each on a copy of the game: it may not crash, the pause it leads to needs a legal
 * answer, and the ending it leads to a reason. An option of a choice is tried with every answer of the decision it
 * asks. The game itself stays at its pause, for whoever plays it on.
 */
final class Explorer {

    /**
     * What a player gives at a pause: an answer, an option, or an option and the answer of the decision it asks.
     */
    record Answer(int player, Followup option, Event event) {

        List<Input> inputs() {
            val inputs = new ArrayList<Input>();
            if (option != null) {
                inputs.add(new Input(player, null, option));
            }
            if (event != null) {
                inputs.add(new Input(player, event, null));
            }
            return inputs;
        }
    }

    /**
     * @param at     the game at the pause of the finding: the one explored, or a copy after an answer
     * @param before the answer that led the copy there, {@code null} for the game explored
     * @param answer what fails there, {@code null} when the journal says it all
     * @param expect what the answer has to do once the bug is fixed
     */
    record Problem(Finding finding, GameEngine at, Answer before, Answer answer, Expectation expect) {
    }

    // The answers of one asked player, those of an option's decision if it asks one; without a decision the option runs.
    private record Offer(int player, Followup option, PlayerDecisionEvent<?> decision, LegalAnswers answers) {
    }

    /**
     * @param stuck why nobody can answer the pause, {@code null} when it goes on
     */
    private record Offers(List<Offer> open, Finding stuck) {
    }

    private final long                           seed;
    private final Playout.Options                options;
    private final Supplier<Optional<GameEngine>> copies;
    private final Consumer<Problem>              problems;
    private final Set<String>                    eventTypes = new TreeSet<>();
    // the decisions tried with their options at the last choice, and the size of the journal there
    private final Set<PlayerDecisionEvent<?>>    triedAhead = new HashSet<>();
    private       int                            aheadOf;
    private       long                           tried;
    private       int                            sampledPauses;

    /**
     * @param copies a copy of the game explored, empty when it doesn't restore
     */
    Explorer(long seed, Playout.Options options, Supplier<Optional<GameEngine>> copies, Consumer<Problem> problems) {
        this.seed = seed;
        this.options = options;
        this.copies = copies;
        this.problems = problems;
    }

    long tried() {
        return tried;
    }

    /**
     * @return at how many pauses a pick had more ways than the cap, so only a sample of them was tried
     */
    int sampledPauses() {
        return sampledPauses;
    }

    /**
     * @return the types of the events that ran on the copies
     */
    Set<String> eventTypes() {
        return eventTypes;
    }

    /**
     * @return the finding that leaves the pause without an answer, empty when the game can go on
     */
    Optional<Finding> explore(GameEngine game, PendingInput pending) {
        // seat 0 is nobody's; from the position alone, so a finding is there again whatever was tried before it
        val random = Bot.random(seed, 0, game.journal().playedSize());
        val offers = offers(game, null, pending);
        val size = game.journal().size();
        val before = size == aheadOf + 1 ? Set.copyOf(triedAhead) : Set.<PlayerDecisionEvent<?>>of();
        triedAhead.clear();
        aheadOf = size;
        var complete = true;
        for (val offer : offers.open()) {
            if (offer.option() == null) {
                challenge(game, offer, random);
            }
            // choosing an option changes nothing before its decision is asked
            if (offer.option() != null || !before.contains(offer.decision())) {
                complete &= tryAll(game, offer, random);
            }
        }
        if (!complete) {
            sampledPauses++;
        }
        tryMotiveCards(game);
        return Optional.ofNullable(offers.stuck());
    }

    // Whether every way of every pick was tried.
    private boolean tryAll(GameEngine game, Offer offer, Random random) {
        val player = offer.player();
        if (offer.option() != null) {
            val chosen = new Answer(player, offer.option(), null);
            val copy = give(game, chosen);
            if (copy.isEmpty()) {
                return true;
            }
            // an auto-pass may answer the decision
            if (offer.decision() == null || !asks(copy.get(), offer.decision())) {
                check(game, chosen, copy.get());
                return true;
            }
            triedAhead.add(offer.decision());
        }
        for (val event : offer.answers().events()) {
            attempt(game, new Answer(player, offer.option(), event));
        }
        var complete = true;
        for (val shape : offer.answers().shapes()) {
            val fillings = Fillings.of(shape, options.fillings(), random);
            complete &= fillings.complete();
            for (val event : fillings.events()) {
                AnswerFinder.legal(game.view(), offer.decision(), event, crashes(game, null, player, offer.option()))
                        .ifPresent(legal -> attempt(game, new Answer(player, offer.option(), legal)));
            }
        }
        return complete;
    }

    // A Cylon Leader may reveal a Motive Card at any pause, without being asked.
    private void tryMotiveCards(GameEngine game) {
        for (val player : game.view().players()) {
            if (player.motiveCards().cards().isEmpty()) {
                continue;
            }
            LegalAnswers.anytime(game.view(), player.number()).events().stream()
                    .filter(RevealMotiveCardEvent.class::isInstance)
                    .forEach(event -> attempt(game, new Answer(player.number(), null, event)));
        }
    }

    private void attempt(GameEngine game, Answer answer) {
        give(game, answer).ifPresent(copy -> check(game, answer, copy));
    }

    // The copy after the answer, empty when it failed.
    private Optional<GameEngine> give(GameEngine game, Answer answer) {
        val copy = copies.get();
        if (copy.isEmpty()) {
            return copy;
        }
        for (val input : answer.inputs()) {
            val failure = Playout.tryApply(copy.get(), input);
            if (failure != null) {
                tried++;
                problems.accept(new Problem(Playout.failed(input, failure), game, null, answer, Expectation.RUNS));
                return Optional.empty();
            }
        }
        return copy;
    }

    private static boolean asks(GameEngine copy, PlayerDecisionEvent<?> decision) {
        return copy.pendingInput().orElse(null) instanceof AwaitingDecision(var asked) && asked.equals(decision);
    }

    // Where the answer led: the game has to go on there, or to have ended for a reason.
    private void check(GameEngine game, Answer answer, GameEngine copy) {
        tried++;
        val from = game.journal().size();
        val entries = copy.journal().entries();
        for (val entry : entries.subList(from, entries.size())) {
            if (entry instanceof JournalEntry.ScopeOpened opened && opened.event() != null) {
                eventTypes.add(opened.event().getClass().getSimpleName());
            }
        }
        Playout.unnamedRolls(copy.journal(), from)
                .forEach(finding -> problems.accept(new Problem(finding, copy, answer, null, null)));
        val pending = copy.pendingInput();
        if (pending.isPresent()) {
            offers(copy, answer, pending.get());
        } else {
            Playout.badEnding(copy.view())
                    .ifPresent(finding -> problems.accept(new Problem(finding, copy, answer, null, null)));
        }
    }

    // What the players asked at a pause may answer. A decision without an answer is a problem.
    private Offers offers(GameEngine at, Answer before, PendingInput pending) {
        val open = new ArrayList<Offer>();
        Finding stuck = null;
        switch (pending) {
            case PendingInput.AwaitingChoice choice -> {
                val inOrder = new ArrayList<>(choice.options());
                inOrder.sort(Comparator.comparing(Followup::toString)); // a set's order may differ between runs
                for (val option : inOrder) {
                    val decision = LegalAnswers.decisionOf(option);
                    val answers = decision == null ? LegalAnswers.NONE
                            : AnswerFinder.answers(at.view(), decision, crashes(at, before, choice.player(), option));
                    if (decision == null || !answers.isEmpty()) {
                        open.add(new Offer(choice.player(), option, decision, answers));
                    } else {
                        problems.accept(new Problem(Playout.deadOption(decision), at, before,
                                new Answer(choice.player(), option, null), Expectation.ANSWERS));
                    }
                }
                if (open.isEmpty()) {
                    stuck = Playout.everyOptionDead(choice);
                    problems.accept(new Problem(stuck, at, before, new Answer(choice.player(), null, null),
                            Expectation.ANSWERS));
                }
            }
            case AwaitingDecision(var decision) -> stuck = offer(at, before, decision, open);
            case PendingInput.AwaitingDecisions set -> {
                for (val player : set.players()) {
                    val dead = offer(at, before, set.decisionOf(player).orElseThrow(), open);
                    stuck = stuck == null ? dead : stuck;
                }
            }
        }
        return new Offers(open, stuck);
    }

    private Finding offer(GameEngine at, Answer before, PlayerDecisionEvent<?> decision, List<Offer> open) {
        val player = decision.playerNumber();
        val answers = AnswerFinder.answers(at.view(), decision, crashes(at, before, player, null));
        if (!answers.isEmpty()) {
            open.add(new Offer(player, null, decision, answers));
            return null;
        }
        val dead = Playout.noAnswer(decision);
        problems.accept(new Problem(dead, at, before, new Answer(player, null, null), Expectation.ANSWERS));
        return dead;
    }

    // Now and then an input the answers don't list: the game rejects it and stays as it was, or takes it, and then the
    // answers were to cover it.
    private void challenge(GameEngine game, Offer offer, Random random) {
        val player = offer.player();
        val decision = offer.decision();
        val classes = LegalAnswers.answerTypes(decision.action());
        if (oneIn(options.probeChance(), random) && !classes.isEmpty()) {
            val asked = new Asked(game.view(), decision, random, crashes(game, null, player, null));
            val event = Candidates.hostile(asked, classes.get(random.nextInt(classes.size())));
            val copy = event == null ? Optional.<GameEngine>empty() : copies.get();
            if (copy.isPresent()) {
                val hostile = new Answer(player, null, event);
                val result = Probe.submit(copy.get(), player, event);
                if (result.finding() != null) {
                    problems.accept(new Problem(result.finding(), game, null, hostile, Expectation.RUNS));
                }
                if (result.taken()) {
                    if (!Playout.covers(offer.answers(), decision, event)) {
                        problems.accept(new Problem(Mutations.missing(event, null), game, null, hostile,
                                Expectation.RUNS));
                    }
                    check(game, hostile, copy.get());
                }
            }
        }
        if (oneIn(options.mutationChance(), random)) {
            val crashes = crashes(game, null, player, null);
            AnswerFinder.find(game.view(), decision, offer.answers(), random, crashes).ifPresent(answer ->
                    Mutations.check(game.view(), decision, offer.answers(), answer, random, crashes));
        }
    }

    private static boolean oneIn(int chance, Random random) {
        return chance > 0 && random.nextInt(chance) == 0;
    }

    // The findings of a search for answers: the candidate one names is the input to give again there.
    private Consumer<Finding> crashes(GameEngine at, Answer before, int asked, Followup option) {
        return finding -> {
            val event = finding.event();
            val player = event instanceof PlayerEvent playerEvent ? playerEvent.playerNumber() : asked;
            problems.accept(event == null
                    ? new Problem(finding, at, before, null, null)
                    : new Problem(finding, at, before, new Answer(player, option, event), Expectation.RUNS));
        };
    }
}
