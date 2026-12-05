package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutMissionCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIDGE;
import static xyz.zlatanov.frakkintoasters.state.card.MissionCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.FAILED;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;

/**
 * A Mission Card from the "Bridge" to the jump's step 3 (rule 12.1.1), where it leaves "Active Mission". Player 1 is Lee
 * Adama, on the "Bridge", and the current player; William Adama, player 2, is the Admiral who chooses the destination.
 */
class MissionTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // Failed, a distance mission lies face down and counts nothing; the jump shuffles it back into the draw pile alone.
    @Test
    void aFailedDistanceMissionIsShuffledBackAtTheJump() {
        start(THE_SEARCH_FOR_HOME, List.of());
        val fuel = game().boards().galactica().fuel();

        bridge(List.of());
        assertEquals(List.of(new MissionFact.Resolved(FAILED), new MissionFact.TurnedFaceDown(),
                new MissionFact.ShuffledBack(THE_SEARCH_FOR_HOME, game().decks().<MissionCard>deck(DeckId.MISSION).cards())),
                missionFacts().subList(1, 4));

        awaitingTheDestination();
        assertNull(game().missions().active());
        assertEquals(0, game().distanceTraveled());
        val deck = game().decks().<MissionCard>deck(DeckId.MISSION);
        assertEquals(MissionCard.values().length, deck.size());
        assertTrue(deck.cards().contains(THE_SEARCH_FOR_HOME));
        assertTrue(deck.discardedCards().isEmpty());
        assertEquals(fuel - 1, game().boards().galactica().fuel());
    }

    // A mission without a distance goes face up onto the discard pile, passed or failed.
    @Test
    void aFailedMissionIsDiscardedAtTheJump() {
        start(RESCUE_HERA, List.of());

        bridge(List.of());
        assertEquals(List.of(new MissionFact.Activated(RESCUE_HERA), new MissionFact.Resolved(FAILED),
                new MissionFact.Discarded(RESCUE_HERA)), missionFacts());

        awaitingTheDestination();
        assertNull(game().missions().active());
        assertEquals(List.of(RESCUE_HERA), game().decks().<MissionCard>deck(DeckId.MISSION).discardedCards());
    }

    // Passed, a distance mission counts at once and goes next to the Objective Card at the jump, still counting.
    @Test
    void aPassedDistanceMissionIsReachedAtTheJump() {
        val politics = IntStream.range(0, 5).mapToObj(i -> new SkillCard(5, CONSOLIDATE_POWER)).toList();
        start(DIGGING_UP_THE_PAST, politics);

        bridge(politics);
        assertEquals(List.of(new MissionFact.Activated(DIGGING_UP_THE_PAST), new MissionFact.Resolved(PASSED),
                new MissionFact.Reached(DIGGING_UP_THE_PAST)), missionFacts());

        awaitingTheDestination();
        assertNull(game().missions().active());
        assertEquals(List.of(DIGGING_UP_THE_PAST), game().missions().reached());
        assertEquals(1, game().distanceTraveled());
    }

    // The jump is scripted right after the turn's Action step, so it follows the mission's effects.
    private void start(MissionCard top, List<SkillCard> hand) {
        val script = all(
                single(new SetUpEarthEvent()),
                all(new SelectCharacterEvent(1, LEE_ADAMA),
                        new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                        new SelectCharacterEvent(4, CHIEF_GALEN_TYROL),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                single(new MoveCharacterEvent(LEE_ADAMA, BRIDGE)),
                single(new PutMissionCardOnTopEvent(top)),
                hand.isEmpty() ? Followup.NONE
                        : all(hand.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(GiveSkillCardEvent[]::new)),
                single(new ActionStepEvent()),
                single(new JumpingTheFleetEvent()),
                CYLONS_WIN);
        engine = new GameEngine(4, Randomness.seeded(42), EARTH, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    // Player 1 activates the "Bridge" and plays his cards into the check; the others play none, and nobody plays an
    // interrupt card.
    private void bridge(List<SkillCard> cards) {
        play(engine -> engine.choose(1, single(new PlayerDecisionEvent<>(1, ActionEvent.class))));
        play(engine -> engine.submit(1, new BridgeEvent(1)));
        for (val player : List.of(2, 3, 4, 1)) {
            assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(player, PlayCardsIntoSkillCheckEvent.class)));
            play(engine -> engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, player == 1 ? cards : List.of())));
        }
        passInterrupts();
    }

    // The mission's effects and the jump's step 3 are over when the Admiral is to choose a destination.
    private void awaitingTheDestination() {
        assertInstanceOf(AwaitingChoice.class, engine.pendingInput().orElseThrow());
        assertEquals(2, ((AwaitingChoice) engine.pendingInput().orElseThrow()).player());
    }

    private List<MissionFact> missionFacts() {
        return engine.journal().facts().stream()
                .filter(MissionFact.class::isInstance)
                .map(MissionFact.class::cast)
                .toList();
    }

    private void passInterrupts() {
        while (engine.pendingInput().flatMap(input -> input.players().stream().findFirst()).orElse(null) instanceof Integer player
                && engine.pendingInput(player).orElseThrow() instanceof AwaitingDecision(var decision)
                && decision.action() == PlayInterruptCardEvent.class) {
            play(engine -> engine.submit(player, PlayInterruptCardEvent.pass(player)));
        }
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void assertWaitingFor(PendingInput expected) {
        assertEquals(EngineStatus.waiting(expected), engine.status(expected.players().getFirst()));
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, 4).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, 4).mapToObj(restored::status).toList());
    }
}
