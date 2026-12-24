package xyz.zlatanov.frakkintoasters.backend.sandbox;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.Journal;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Followup.Single;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveSkillCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutCrisisCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.fuzz.Repro;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.fuzz.Repro.Expectation.RESTORES;
import static xyz.zlatanov.frakkintoasters.state.board.Location.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.character.Character.ANASTASIA_DEE_DUALLA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.POWER_FAILURE;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.STARVATION_IN_DOGSVILLE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.INVESTIGATIVE_COMMITTEE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.JURY_RIGGED;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.POLITICAL_PROWESS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

/**
 * The sandbox games kept beside the scripted turns, each stopped inside what it keeps restorable: a set of decisions
 * partly answered in an interrupt window and before a skill check, and "Political Prowess" in its window. They are
 * played as a sandbox user would: a seeded start, setup events, then answers. The input left in each has to leave a
 * journal that restores to the same game.
 */
final class ExampleJournals {

    private static final long            SEED       = 1;
    // One of each pool, as the first players choose (rule A3.7). The first player, Baltar, may take the "Admiral's
    // Quarters" action, which William Adama's "Emotionally Attached" forbids him.
    private static final List<Character> CHARACTERS = List.of(GAIUS_BALTAR, WILLIAM_ADAMA, ANASTASIA_DEE_DUALLA);

    private ExampleJournals() {
    }

    static void write() {
        write("set-interrupt-window.json", interruptWindow());
        write("set-cards-before-check.json", cardsBeforeCheck());
        write("window-political-prowess.json", politicalProwess());
    }

    // "Starvation in Dogsville" rolls a die at once, and the two other players hold "Strategic Planning" for the
    // window before it. One has played his card.
    static Repro interruptWindow() {
        val engine = charactersChosen();
        engine.inject(new PutCrisisCardOnTopEvent(STARVATION_IN_DOGSVILLE));
        others(engine).forEach(player -> engine.inject(
                new GiveSkillCardToPlayerEvent(player, new SkillCard(3, STRATEGIC_PLANNING))));
        playUntil(engine, ExampleJournals::setPending);
        val first = set(engine).players().getFirst();
        engine.submit(first, PlayInterruptCardEvent.play(first, card(engine, first, STRATEGIC_PLANNING)));
        val last = set(engine).players().getFirst();
        return new Repro(copy(engine), SEED, last, null,
                PlayInterruptCardEvent.play(last, card(engine, last, STRATEGIC_PLANNING)), RESTORES);
    }

    // "Power Failure"'s check: the two other players hold a card to play before it, so both are asked at once. One has
    // played his card.
    static Repro cardsBeforeCheck() {
        val engine = charactersChosen();
        engine.inject(new PutCrisisCardOnTopEvent(POWER_FAILURE));
        val others = others(engine);
        engine.inject(new GiveSkillCardToPlayerEvent(others.getFirst(), new SkillCard(3, INVESTIGATIVE_COMMITTEE)));
        engine.inject(new GiveSkillCardToPlayerEvent(others.getLast(), new SkillCard(1, JURY_RIGGED)));
        playUntil(engine, ExampleJournals::setPending);
        val first = set(engine).players().getFirst();
        val played = engine.view().player(first).skillCards().cards().stream()
                .filter(card -> card.type().playableBeforeSkillCheck())
                .findFirst()
                .orElseThrow();
        engine.submit(first, new PlayCardsBeforeSkillCheckEvent(first, played));
        val last = set(engine).players().getFirst();
        return new Repro(copy(engine), SEED, last, null, new PlayCardsBeforeSkillCheckEvent(last), RESTORES);
    }

    // The current player takes the "Admiral's Quarters" action, another holds the one "Political Prowess" and plays it
    // in its window, which then asks him whether the check passes or fails.
    static Repro politicalProwess() {
        val engine = charactersChosen();
        val current = engine.view().turn().currentPlayerNumber();
        val others = others(engine);
        val holder = holderOf(engine, POLITICAL_PROWESS).orElse(others.getFirst());
        if (holderOf(engine, POLITICAL_PROWESS).isEmpty()) {
            engine.inject(new GiveSkillCardToPlayerEvent(holder, new SkillCard(6, POLITICAL_PROWESS)));
        }
        engine.inject(new MoveCharacterEvent(engine.view().player(current).character(), ADMIRALS_QUARTERS));
        val takeAnAction = single(new PlayerDecisionEvent<>(current, ActionEvent.class));
        playUntil(engine, game -> game.pendingInput().orElseThrow() instanceof AwaitingChoice(var ignored, var options)
                && options.contains(takeAnAction));
        engine.choose(current, takeAnAction);
        val target = others.stream().filter(player -> player != holder).findFirst().orElseThrow();
        engine.submit(current, new AdmiralsQuartersEvent(current, target));
        engine.submit(holder, PlayInterruptCardEvent.play(holder, card(engine, holder, POLITICAL_PROWESS)));
        return new Repro(copy(engine), SEED, holder, single(new PoliticalProwessEvent(holder, false)), null, RESTORES);
    }

    private static void write(String name, Repro repro) {
        RegressionJournals.write(RegressionJournals.DIRECTORY.resolve(name), repro, null);
    }

    // As the backend's sandbox engine, it takes the only answers itself.
    private static GameEngine charactersChosen() {
        val engine = GameEngine.start(CHARACTERS.size(), SEED).takeOnlyAnswers();
        playUntil(engine, game -> game.view().players().stream().allMatch(player -> player.character() != null));
        return engine;
    }

    // Answers as a sandbox user who only wants to get there: the next of the characters, a pass where a choice offers
    // one, the top section of a Crisis Card, any legal answer otherwise.
    private static void playUntil(GameEngine engine, Predicate<GameEngine> there) {
        val random = new Random(SEED);
        for (int inputs = 0; !there.test(engine); inputs++) {
            if (inputs > 200) {
                throw new IllegalStateException("The example never got there: " + engine.pendingInput());
            }
            switch (engine.pendingInput().orElseThrow(() -> new IllegalStateException("The game ended"))) {
                case AwaitingDecision(var decision) -> answer(engine, decision, random);
                case AwaitingDecisions set -> answer(engine, set.first().decision(), random);
                case AwaitingChoice(int player, var options) -> engine.choose(player, pick(options));
            }
        }
    }

    private static void answer(GameEngine engine, PlayerDecisionEvent<?> decision, Random random) {
        val player = decision.playerNumber();
        if (decision.action() == SelectCharacterEvent.class) {
            val chosen = (int) engine.view().players().stream().filter(other -> other.character() != null).count();
            engine.submit(player, new SelectCharacterEvent(player, CHARACTERS.get(chosen)));
            return;
        }
        engine.submit(player, AnswerFinder.find(engine.view(), decision, random, finding -> {
        }).orElseThrow());
    }

    private static Followup pick(Set<Followup> options) {
        return options.stream()
                .filter(option -> option instanceof Single(NoOpEvent ignored))
                .findFirst()
                .or(() -> options.stream()
                        .filter(option -> option instanceof Single(ChooseCrisisSectionEvent chosen) && chosen.section() == TOP)
                        .findFirst())
                .orElse(options.iterator().next());
    }

    // a secret one: the starting hands are picked in the open
    private static boolean setPending(GameEngine engine) {
        return engine.pendingInput().orElseThrow() instanceof AwaitingDecisions set && set.secret();
    }

    private static AwaitingDecisions set(GameEngine engine) {
        return (AwaitingDecisions) engine.pendingInput().orElseThrow();
    }

    // clockwise from the current player
    private static List<Integer> others(GameEngine engine) {
        val current = engine.view().turn().currentPlayerNumber();
        return engine.view().players().stream().map(PlayerView::number).filter(player -> player != current).toList();
    }

    private static Optional<Integer> holderOf(GameEngine engine, SkillCardType type) {
        return engine.view().players().stream()
                .filter(player -> player.skillCards().cards().stream().anyMatch(card -> card.type() == type))
                .map(PlayerView::number)
                .findFirst();
    }

    private static SkillCard card(GameEngine engine, int player, SkillCardType type) {
        return engine.view().player(player).skillCards().cards().stream()
                .filter(card -> card.type() == type)
                .findFirst()
                .orElseThrow();
    }

    private static Journal copy(GameEngine engine) {
        return new Journal(engine.journal().entries());
    }
}
