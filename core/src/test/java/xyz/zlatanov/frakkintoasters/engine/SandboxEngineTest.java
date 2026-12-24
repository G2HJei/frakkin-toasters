package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.EventInjected;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.*;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.CrossroadsFact;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.fuzz.AnswerFinder;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Random;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.LAURA_ROSLIN;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;

class SandboxEngineTest {

    // Each undo goes back to the last pause before that asks a player for one of two answers or more, in secret never.
    @Test
    void aSeededGameUndoneOverAndOverGivesTheGameOfEachPauseThatAsks() {
        val engine = ScriptedTurns.start();
        val snapshots = new ArrayList<GameSnapshot>();
        val asks = new ArrayList<Boolean>();
        snapshots.add(snapshot(engine));
        asks.add(asksForAnAnswer(engine));
        for (val input : ScriptedTurns.inputs()) {
            input.apply(engine.view()).applyTo(engine);
            snapshots.add(snapshot(engine));
            asks.add(engine.pendingInput().isPresent() && asksForAnAnswer(engine));
        }

        for (int pause = snapshots.size() - 2; pause >= 0; pause--) {
            if (asks.get(pause)) {
                engine.undo();
                assertEquals(snapshots.get(pause), snapshot(engine), "pause " + pause);
            }
        }
        assertThrows(InvalidActionException.class, engine::undo); // before the first pause that asks there is nothing
    }

    @Test
    void undoThenTheSameInputsGiveTheSameGame() {
        val engine = ScriptedTurns.start();
        val inputs = ScriptedTurns.inputs();
        val snapshots = new ArrayList<GameSnapshot>(List.of(snapshot(engine)));
        for (val input : inputs.subList(0, 6)) {
            input.apply(engine.view()).applyTo(engine);
            snapshots.add(snapshot(engine));
        }

        engine.undo();
        val pause = snapshots.lastIndexOf(snapshot(engine));
        for (val input : inputs.subList(pause, 6)) {
            input.apply(engine.view()).applyTo(engine);
        }

        assertEquals(snapshots.getLast(), snapshot(engine));
    }

    @Test
    void theSameSeedAndInputsWithARestoreInTheMiddleGiveTheSameGame() {
        val straight = ScriptedTurns.play();
        var engine = ScriptedTurns.start();
        val inputs = ScriptedTurns.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            if (i == 4 || i == 11) {
                engine = GameEngine.restore(engine.journal(), ScriptedTurns.SEED);
            }
            inputs.get(i).apply(engine.view()).applyTo(engine);
        }

        assertEquals(snapshot(straight), snapshot(engine));
    }

    @Test
    void aRestoredSeededGameUndoesItsInputsToo() {
        val engine = ScriptedTurns.start();
        val inputs = ScriptedTurns.inputs();
        inputs.get(0).apply(engine.view()).applyTo(engine);
        val first = snapshot(engine);
        inputs.get(1).apply(engine.view()).applyTo(engine);

        val restored = GameEngine.restore(engine.journal(), ScriptedTurns.SEED);
        restored.undo();

        assertEquals(first, snapshot(restored));
    }

    @TestFactory
    Stream<DynamicTest> eachSetupEventInjectedAndRestoredGivesTheSameGame() {
        List<Function<GameView, SandboxEvent>> setups = List.of(
                game -> new PutCrisisCardOnTopEvent(game.decks().<CrisisCard>deck(DeckId.CRISIS).cards().get(5)),
                game -> new PutDestinationCardOnTopEvent(game.decks().<DestinationCard>deck(DeckId.DESTINATION).cards().get(3)),
                game -> new PutSkillCardOnTopEvent(game.decks().<SkillCard>deck(DeckId.TACTICS).cards().get(4)),
                game -> new PutDestinyCardOnTopEvent(game.decks().<SkillCard>deck(DeckId.PILOTING).cards().get(2)),
                game -> new GiveSkillCardToPlayerEvent(2, game.decks().<SkillCard>deck(DeckId.ENGINEERING).cards().get(1)),
                game -> new MoveCharacterEvent(WILLIAM_ADAMA, ARMORY),
                game -> new PlaceShipEvent(ShipType.BASESTAR, GALACTICA_SPACE_1),
                game -> new PlaceShipEvent(ShipType.HEAVY_RAIDER, GALACTICA_SPACE_7_8),
                game -> new PlaceShipEvent(ShipType.CIVILIAN, GALACTICA_SPACE_5_6),
                game -> new ChangeResourceEvent(Resource.FOOD, -3),
                game -> new SetJumpPreparationEvent(JumpPreparation.MINUS_3),
                game -> new DamageLocationEvent(ARMORY),
                game -> new AssignTitleEvent(Title.PRESIDENT, WILLIAM_ADAMA));
        return IntStream.range(0, setups.size()).mapToObj(index -> DynamicTest.dynamicTest("setup " + index, () -> {
            val engine = afterTheCharacters();
            val setup = setups.get(index).apply(engine.view());
            val before = engine.journal().size();

            engine.inject(setup);

            assertEquals(new EventInjected(setup), engine.journal().entries().get(before));
            val restored = GameEngine.restore(engine.journal(), ScriptedTurns.SEED);
            assertEquals(snapshot(engine), snapshot(restored));
            assertEquals(engine.pendingInput(), restored.pendingInput()); // the input it was injected ahead of
        }));
    }

    @Test
    void aSetupChangesTheGameAsItSays() {
        val engine = afterTheCharacters();
        val crisis = engine.view().decks().<CrisisCard>deck(DeckId.CRISIS).cards().get(7);
        val crisisCards = engine.view().decks().crisisCardsLeft();

        engine.inject(new PutCrisisCardOnTopEvent(crisis));
        engine.inject(new AssignTitleEvent(Title.ADMIRAL, LAURA_ROSLIN));

        assertEquals(crisis, engine.view().decks().<CrisisCard>deck(DeckId.CRISIS).cards().getFirst());
        assertEquals(crisisCards, engine.view().decks().crisisCardsLeft()); // no copy appeared
        assertEquals(LAURA_ROSLIN, engine.view().admiral());
    }

    @Test
    void aDestinationReachedAddsItsDistanceWithoutAJump() {
        val engine = afterTheCharacters();
        val card = engine.view().decks().<DestinationCard>deck(DeckId.DESTINATION).cards().get(5);

        engine.inject(new AddReachedDestinationEvent(card));

        assertEquals(List.of(card), engine.view().destinations());
        assertEquals(card.distance(), engine.view().distanceTraveled());
        assertFalse(engine.view().decks().<DestinationCard>deck(DeckId.DESTINATION).cards().contains(card));
        assertThrows(InvalidActionException.class, () -> engine.inject(new AddReachedDestinationEvent(card)));
    }

    // A sandbox brought to 8 distance goes into the Ionian Nebula's Crossroads phase, as a jump there would.
    @Test
    void reachingTheCrossroadsDistanceBeginsThePhase() {
        val engine = GameEngine.start(4, 42, ObjectiveCard.IONIAN_NEBULA);
        val random = new Random(42);
        while (engine.view().turn().number() == 0) {
            switch (engine.pendingInput().orElseThrow()) {
                case AwaitingDecision(var decision) -> engine.submit(decision.playerNumber(),
                        AnswerFinder.find(engine.view(), decision, random, finding -> {}).orElseThrow());
                case AwaitingChoice choice -> engine.choose(choice.player(), choice.options().iterator().next());
                case AwaitingDecisions(var decisions) -> engine.submit(decisions.getFirst().playerNumber(),
                        AnswerFinder.find(engine.view(), decisions.getFirst(), random, finding -> {}).orElseThrow());
            }
        }

        while (engine.view().distanceTraveled() < 8) {
            assertNull(engine.view().crossroads());
            val farthest = engine.view().decks().<DestinationCard>deck(DeckId.DESTINATION).cards().stream()
                    .max(Comparator.comparingInt(DestinationCard::distance))
                    .orElseThrow();
            engine.inject(new AddReachedDestinationEvent(farthest));
        }
        BattlePlacement.placeTheLastBasestar(engine);

        assertNotNull(engine.view().crossroads());
        assertTrue(engine.journal().facts().stream().anyMatch(CrossroadsFact.CardDealt.class::isInstance));
    }

    @Test
    void undoAfterAnInjectedEventRemovesIt() {
        val engine = afterTheCharacters();
        val before = snapshot(engine);
        val size = engine.journal().size();

        engine.inject(new ChangeResourceEvent(Resource.MORALE, -2));
        engine.undo();

        assertEquals(before, snapshot(engine));
        assertEquals(size + 1, engine.journal().size());
        assertEquals(new Undone(null), engine.journal().entries().getLast());
    }

    @Test
    void anInvalidSetupChangesNothingAndASetupIsNeverAnAnswer() {
        val engine = afterTheCharacters();
        val size = engine.journal().size();

        assertThrows(InvalidActionException.class, () -> engine.inject(new ChangeResourceEvent(Resource.FUEL, 20)));
        assertThrows(InvalidActionException.class, () -> engine.inject(new DamageLocationEvent(GALACTICA_SPACE_1)));
        assertEquals(size, engine.journal().size());
        val asked = engine.pendingInput().orElseThrow().players().getFirst();
        assertThrows(InvalidActionException.class, () -> engine.submit(asked, new ChangeResourceEvent(Resource.FUEL, 1)));
    }

    private static GameEngine afterTheCharacters() {
        val engine = ScriptedTurns.start();
        for (val input : ScriptedTurns.inputs().subList(0, 3)) {
            input.apply(engine.view()).applyTo(engine);
        }
        return engine;
    }

    private static boolean asksForAnAnswer(GameEngine engine) {
        return switch (engine.pendingInput().orElseThrow()) {
            case AwaitingChoice choice -> choice.options().size() >= 2;
            case AwaitingDecisions set -> set.decisions().stream().anyMatch(decision -> asksForAnAnswer(engine, decision));
            case AwaitingDecision(var decision) -> asksForAnAnswer(engine, decision);
        };
    }

    private static boolean asksForAnAnswer(GameEngine engine, PlayerDecisionEvent<?> decision) {
        val answers = LegalAnswers.of(engine.view(), decision);
        return !SecretEvent.class.isAssignableFrom(decision.action()) && !answers.isEmpty() && answers.only().isEmpty();
    }

    private static GameSnapshot snapshot(GameEngine engine) {
        return GameSnapshot.of((Game) engine.view());
    }
}
