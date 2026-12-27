package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus.Finished;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact.InterruptCardResolved;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact.InterruptWindowOpened;
import xyz.zlatanov.frakkintoasters.engine.pass.PassMode;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;
import xyz.zlatanov.frakkintoasters.engine.pass.PassToggles;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollDieEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.TiebreakInterruptCardsEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforePilotedViperAttack;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.Team.CYLONS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * "Keep Tabs on Visitor" fails with a die roll: "If 4 or lower, -2 population."
 */
class InterruptWindowTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private static final SkillCard STRATEGIC_PLANNING_3 = new SkillCard(3, STRATEGIC_PLANNING);
    private static final SkillCard STRATEGIC_PLANNING_4 = new SkillCard(4, STRATEGIC_PLANNING);
    private static final SkillCard EVASIVE_MANOEUVRES_1 = new SkillCard(1, EVASIVE_MANOEUVRES);
    private static final SkillCard CALCULATIONS_1       = new SkillCard(1, CALCULATIONS);

    private static final GameOptions WAIT = GameOptions.builder().waitForInterrupts(true).build();

    private static final PassModes KEEP_FIRST = new PassModes(Map.of(PassToggles.TIEBREAK_POLICY, PassMode.KEEP_FIRST));

    private static final Followup TWO_HOLDERS = all(setUp(),
            all(new GiveSkillCardEvent(2, STRATEGIC_PLANNING_3), new GiveSkillCardEvent(3, STRATEGIC_PLANNING_4)),
            single(new KeepTabsOnVisitorFailEvent()),
            CYLONS_WIN);

    private GameEngine engine;

    @Test
    void aWindowWithoutHoldersDoesNotPause() {
        start(all(setUp(), single(new KeepTabsOnVisitorFailEvent()), CYLONS_WIN));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(2, count(scopesOpened(), OpenInterruptWindowEvent.class)); // before and after the roll
        assertTrue(engine.journal().facts().stream().noneMatch(InterruptWindowOpened.class::isInstance));
        assertPopulationAfterKeepTabsOnVisitor();
    }

    // "Play before any die roll to add 2 to the result."
    @Test
    void aHeldCardPausesTheGameAtItsWindowInSecret() {
        start(all(setUp(), single(new GiveSkillCardEvent(2, STRATEGIC_PLANNING_3)), single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class)));
        assertEquals(EngineStatus.waiting(), engine.status(1)); // the others don't learn who holds a card
        assertEquals(EngineStatus.waiting(), engine.status(3));

        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(STRATEGIC_PLANNING), engine.view().turn().dieRoll().cards());
        assertEquals(2, engine.view().turn().dieRoll().modifier());
        assertEquals(List.of(), engine.view().player(2).skillCards().cards());
        assertPopulationAfterKeepTabsOnVisitor();
    }

    @Test
    void aPassIsAnAnswerToo() {
        start(all(setUp(), single(new GiveSkillCardEvent(2, STRATEGIC_PLANNING_3)), single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        play(engine -> engine.submit(2, PlayInterruptCardEvent.pass(2)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(), engine.view().turn().dieRoll().cards());
        assertEquals(List.of(STRATEGIC_PLANNING_3), engine.view().player(2).skillCards().cards());
    }

    // Both holders are asked at once, and neither learns of the other. "Limit of 1 "Strategic Planning" card used per
    // die roll": the current player decides which one stands, and the other goes back to its owner's hand (rule 13.3).
    // The game is restored inside the window and goes on from there.
    @Test
    void twoStrategicPlanningCardsGoToTheCurrentPlayer() {
        start(TWO_HOLDERS);
        val second = new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class);
        val third = new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class);

        assertEquals(Optional.of(new AwaitingDecisions(List.of(second, third))), engine.pendingInput());
        assertEquals(List.of(EngineStatus.waiting(), EngineStatus.waiting(new AwaitingDecision(second)),
                EngineStatus.waiting(new AwaitingDecision(third))), statuses(engine));
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, STRATEGIC_PLANNING_4)));
        assertEquals(List.of(EngineStatus.waiting(), EngineStatus.waiting(new AwaitingDecision(second)),
                EngineStatus.waiting()), statuses(engine));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));

        // The current player sees the two cards as his options.
        val kept2 = single(new TiebreakInterruptCardsEvent(new PlayedInterruptCard(2, STRATEGIC_PLANNING_3, null)));
        val kept3 = single(new TiebreakInterruptCardsEvent(new PlayedInterruptCard(3, STRATEGIC_PLANNING_4, null)));
        assertWaitingFor(new AwaitingChoice(1, new LinkedHashSet<>(List.of(kept2, kept3))));
        engine = GameEngine.restore(engine.journal());
        play(engine -> engine.choose(1, kept3));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(STRATEGIC_PLANNING), engine.view().turn().dieRoll().cards());
        assertEquals(2, engine.view().turn().dieRoll().modifier());
        assertEquals(List.of(STRATEGIC_PLANNING_3), engine.view().player(2).skillCards().cards());
        assertEquals(List.of(), engine.view().player(3).skillCards().cards());
    }

    // The current player's "Keep first": the card of the closest other player in turn order stays, his own last, and he
    // isn't asked. Player 2's turn: player 3 comes next, then player 1, then himself.
    @Test
    void theTiebreakPolicyKeepsTheCardOfTheClosestOtherPlayer() {
        val own = new SkillCard(5, STRATEGIC_PLANNING);

        assertEquals(new PlayedInterruptCard(3, STRATEGIC_PLANNING_4, null),
                keptFirst(2, Map.of(1, STRATEGIC_PLANNING_3, 2, own, 3, STRATEGIC_PLANNING_4)));
        assertEquals(new PlayedInterruptCard(1, STRATEGIC_PLANNING_3, null),
                keptFirst(2, Map.of(1, STRATEGIC_PLANNING_3, 2, own)));
        assertEquals(new PlayedInterruptCard(2, STRATEGIC_PLANNING_3, null),
                keptFirst(1, Map.of(2, STRATEGIC_PLANNING_3, 3, STRATEGIC_PLANNING_4)));
    }

    // Each conflict on its own: "Strategic Planning" of players 2 and 4, "Best of the Best" of players 1 and 3.
    @Test
    void theTiebreakPolicyKeepsTheClosestCardOfEachConflict() {
        val own = new SkillCard(4, BEST_OF_THE_BEST);
        val best = new SkillCard(5, BEST_OF_THE_BEST);
        start(4, 42, all(setUp(), single(new SelectCharacterEvent(4, KARL_HELO_AGATHON)),
                all(new GiveSkillCardEvent(1, own), new GiveSkillCardEvent(2, STRATEGIC_PLANNING_3),
                        new GiveSkillCardEvent(3, best), new GiveSkillCardEvent(4, STRATEGIC_PLANNING_4)),
                all(new OpenInterruptWindowEvent(new BeforePilotedViperAttack(RollFor.OTHER, 1)), new RollDieEvent()),
                CYLONS_WIN));
        engine.withPassModes(1, KEEP_FIRST);

        play(engine -> engine.submit(1, PlayInterruptCardEvent.play(1, own)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, best)));
        play(engine -> engine.submit(4, PlayInterruptCardEvent.play(4, STRATEGIC_PLANNING_4)));

        assertEquals(new Finished(CYLONS), engine.status(1)); // one of each a roll, so nobody is asked again
        assertEquals(List.of(new PlayedInterruptCard(2, STRATEGIC_PLANNING_3, null), new PlayedInterruptCard(3, best, null)),
                resolvedCards());
        assertEquals(List.of(own), engine.view().player(1).skillCards().cards());
        assertEquals(List.of(STRATEGIC_PLANNING_4), engine.view().player(4).skillCards().cards());
    }

    // Only the current player's policy counts, and one he sets while he is asked settles the tie at once.
    @Test
    void theTiebreakPolicyIsTheCurrentPlayers() {
        start(TWO_HOLDERS);
        engine.withPassModes(2, KEEP_FIRST).withPassModes(3, KEEP_FIRST);
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, STRATEGIC_PLANNING_4)));
        assertInstanceOf(AwaitingChoice.class, engine.pendingInput().orElseThrow());

        play(engine -> engine.changePassModes(1, KEEP_FIRST));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(new PlayedInterruptCard(2, STRATEGIC_PLANNING_3, null)), resolvedCards());
        assertEquals(KEEP_FIRST, engine.passModes(1)); // it isn't used up
    }

    // What the holders play lies clockwise from the current player, whoever answered first, so the game is the same.
    @Test
    void theHoldersAnswersGiveTheSameGameInAnyOrder() {
        val inOrder = new GameEngine(3, Randomness.seeded(42), ObjectiveCard.KOBOL, WAIT, new ScriptEvent(TWO_HOLDERS));
        start(TWO_HOLDERS);

        inOrder.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3));
        inOrder.submit(3, PlayInterruptCardEvent.play(3, STRATEGIC_PLANNING_4));
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, STRATEGIC_PLANNING_4)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));

        assertEquals(snapshot(inOrder), snapshot(engine));
        assertEquals(statuses(inOrder), statuses(engine));
    }

    // "Evasive Maneuvers": "Play after any viper is attacked to reroll the die." The window opens again on the new roll,
    // and nobody holds a card for it any more.
    @Test
    void evasiveManoeuvresRerollsARaidersAttack() {
        start(all(setUp(),
                all(new GiveSkillCardEvent(2, EVASIVE_MANOEUVRES_1),
                        new LaunchViperEvent(1, VIPER, GALACTICA_SPACE_2),
                        new PlaceRaiderEvent(GALACTICA_SPACE_2),
                        new ActivateRaidersEvent()),
                CYLONS_WIN));

        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class)));
        assertEquals(1, count(scopesOpened(), RollDieEvent.class));

        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, EVASIVE_MANOEUVRES_1)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
        assertEquals(List.of(EVASIVE_MANOEUVRES), engine.view().turn().dieRoll().cards());
        assertEquals(0, engine.view().turn().dieRoll().modifier()); // the viper is unmanned
    }

    // An attacked viper takes "Calculations" and "Evasive Maneuvers", one after the other: the rest is offered again once
    // the first has resolved, and the reroll keeps the +1 (rule A2.1.1.10). Seed 10 rolls a 7, which +1 makes a hit that
    // destroys the viper, so "Calculations" counts.
    @Test
    void aPlayerPlaysTheOtherCardOnceTheFirstHasResolved() {
        start(10, all(setUp(),
                all(new GiveSkillCardEvent(2, EVASIVE_MANOEUVRES_1), new GiveSkillCardEvent(2, CALCULATIONS_1),
                        new LaunchViperEvent(1, VIPER, GALACTICA_SPACE_2),
                        new PlaceRaiderEvent(GALACTICA_SPACE_2),
                        new ActivateRaidersEvent()),
                CYLONS_WIN));

        assertThrows(InvalidActionException.class,
                () -> engine.submit(2, PlayInterruptCardEvent.play(2, 1, EVASIVE_MANOEUVRES_1, CALCULATIONS_1)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, 1, CALCULATIONS_1)));
        assertEquals(1, count(scopesOpened(), RollDieEvent.class));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, EVASIVE_MANOEUVRES_1)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(2, count(scopesOpened(), RollDieEvent.class));
        assertEquals(List.of(CALCULATIONS, EVASIVE_MANOEUVRES), engine.view().turn().dieRoll().cards());
        assertEquals(1, engine.view().turn().dieRoll().modifier());
        assertEquals(List.of(), engine.view().player(2).skillCards().cards());
    }

    // Without the option "Wait for interrupt cards" the first card played counts, and the engine passes for the other holder.
    @Test
    void anInstantCardClosesTheWindowToTheOthers() {
        startInstant(TWO_HOLDERS);
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, STRATEGIC_PLANNING_4)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(STRATEGIC_PLANNING), engine.view().turn().dieRoll().cards());
        assertEquals(2, engine.view().turn().dieRoll().modifier());
        assertEquals(List.of(STRATEGIC_PLANNING_3), engine.view().player(2).skillCards().cards());
        assertEquals(List.of(), engine.view().player(3).skillCards().cards());
        assertEquals(0, count(scopesOpened(), TiebreakInterruptCardsEvent.class));
    }

    @Test
    void aPassLeavesAnInstantWindowOpenToTheOthers() {
        startInstant(TWO_HOLDERS);
        engine.takeOnlyAnswers();

        play(engine -> engine.submit(3, PlayInterruptCardEvent.pass(3)));
        assertEquals(EngineStatus.waiting(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class))),
                engine.status(2));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));

        assertEquals(new Finished(CYLONS), engine.status(1));
        assertEquals(List.of(STRATEGIC_PLANNING), engine.view().turn().dieRoll().cards());
        assertEquals(List.of(STRATEGIC_PLANNING_4), engine.view().player(3).skillCards().cards());
    }

    @Test
    void anInstantCardLeavesTheOthersOnlyAPass() {
        startInstant(TWO_HOLDERS);
        play(engine -> engine.submit(3, PlayInterruptCardEvent.play(3, STRATEGIC_PLANNING_4)));

        assertThrows(InvalidActionException.class,
                () -> engine.submit(2, PlayInterruptCardEvent.play(2, STRATEGIC_PLANNING_3)));
        play(engine -> engine.submit(2, PlayInterruptCardEvent.pass(2)));

        assertEquals(new Finished(CYLONS), engine.status(1));
    }

    @Test
    void anAnswerNamesACardForTheWindow() {
        start(all(setUp(), single(new GiveSkillCardEvent(2, STRATEGIC_PLANNING_3)), single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));

        assertThrows(InvalidActionException.class,
                () -> engine.submit(2, PlayInterruptCardEvent.play(2, EVASIVE_MANOEUVRES_1)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class)));
    }

    // Each plays his card before the roll in the current player's turn, whose policy settles the tie.
    private PlayedInterruptCard keptFirst(int currentPlayer, Map<Integer, SkillCard> cards) {
        start(all(setUp(),
                single(new OpsEvent(ops -> ops.changeCurrentPlayer(currentPlayer))),
                all(cards.entrySet().stream()
                        .map(card -> new GiveSkillCardEvent(card.getKey(), card.getValue()))
                        .toArray(Event[]::new)),
                single(new KeepTabsOnVisitorFailEvent()),
                CYLONS_WIN));
        engine.withPassModes(currentPlayer, KEEP_FIRST);
        cards.forEach((player, card) -> play(engine -> engine.submit(player, PlayInterruptCardEvent.play(player, card))));

        assertEquals(new Finished(CYLONS), engine.status(1));
        val kept = resolvedCards();
        assertEquals(1, kept.size());
        cards.forEach((player, card) -> assertEquals(player == kept.getFirst().playerNumber() ? List.of() : List.of(card),
                engine.view().player(player).skillCards().cards()));
        return kept.getFirst();
    }

    private List<PlayedInterruptCard> resolvedCards() {
        return engine.journal().facts().stream()
                .filter(InterruptCardResolved.class::isInstance)
                .map(fact -> ((InterruptCardResolved) fact).card())
                .toList();
    }

    // William Adama, Laura Roslin and Kara Thrace, with empty hands. Player 1 is the current player.
    private static Followup setUp() {
        return all(
                new SelectCharacterEvent(1, WILLIAM_ADAMA),
                new SelectCharacterEvent(2, LAURA_ROSLIN),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                new CreateDestinyDeckEvent());
    }

    private void start(Followup script) {
        start(42, script);
    }

    private void start(long seed, Followup script) {
        start(3, seed, script);
    }

    private void start(int players, long seed, Followup script) {
        engine = new GameEngine(players, Randomness.seeded(seed), ObjectiveCard.KOBOL, WAIT, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void startInstant(Followup script) {
        engine = new GameEngine(3, Randomness.seeded(42), ObjectiveCard.KOBOL, GameOptions.DEFAULT, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertPopulationAfterKeepTabsOnVisitor() {
        val lost = engine.view().turn().dieRoll().result() <= 4 ? 2 : 0;
        assertEquals(12 - lost, engine.view().boards().galactica().population());
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(snapshot(engine), snapshot(restored));
        assertEquals(statuses(engine), statuses(restored));
    }

    private List<Event> scopesOpened() {
        return engine.journal().entries().stream()
                .filter(ScopeOpened.class::isInstance)
                .map(entry -> ((ScopeOpened) entry).event())
                .toList();
    }

    private static long count(List<Event> events, Class<?> type) {
        return events.stream().filter(type::isInstance).count();
    }

    // The view is the game itself.
    private static GameSnapshot snapshot(GameEngine engine) {
        return GameSnapshot.of((Game) engine.view());
    }

    private static List<EngineStatus> statuses(GameEngine engine) {
        return IntStream.rangeClosed(1, 3).mapToObj(engine::status).toList();
    }
}
