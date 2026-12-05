package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.character.CharacterMoves;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.DatastreamEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.DatastreamPickEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.HybridTankEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.PlaceRebelBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.PlaceRebelBasestarEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.rebelbasestar.ReorderTopCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.GiveSuperCrisisCardToPlayerEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.PICK_FROM_PILOTING;
import static xyz.zlatanov.frakkintoasters.state.board.Allegiance.CYLON;
import static xyz.zlatanov.frakkintoasters.state.board.Allegiance.HUMAN;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard.FIGHTING_BLIND;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.PILOTING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EVASIVE_MANOEUVRES;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.THE_FARM;

/**
 * The Rebel Basestar (rule 9.10) in an Earth game. Player 1 is the current player and plays the character each test
 * names, William Adama is player 2, Kara "Starbuck" Thrace player 3 and Galen Tyrol player 4.
 */
class RebelBasestarTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private static final SkillCard REPAIR_CARD = new SkillCard(1, REPAIR);

    private GameEngine engine;

    // Until "Cylon Civil War" puts it in play, its locations aren't on the table, and a Kobol game never has it.
    @Test
    void outOfPlayUntilPlacedAndNeverInKobol() {
        start(KOBOL, all(setUp(LEE_ADAMA), CYLONS_WIN));
        assertFalse(PlaceRebelBasestarEventProcessor.canPlace(game()));

        start(EARTH, all(setUp(LEE_ADAMA), CYLONS_WIN));
        assertTrue(PlaceRebelBasestarEventProcessor.canPlace(game()));
        assertFalse(game().inPlay(HYBRID_TANK));
        assertFalse(CharacterMoves.mayEnter(game(), game().player(1), HYBRID_TANK));
        assertNull(projection().rebelBasestar());
    }

    // The projection shows the board with its marker's side once it is in play.
    @Test
    void theProjectionShowsTheBoardAndItsSide() {
        start(EARTH, all(setUp(LEE_ADAMA), placed(HUMAN), single(new MoveCharacterEvent(LEE_ADAMA, RAIDER_BAY)),
                CYLONS_WIN));

        val board = projection().rebelBasestar();
        assertEquals(HUMAN, board.allegiance());
        assertEquals(List.of(HYBRID_TANK, DATASTREAM, RAIDER_BAY), board.locations().stream()
                .map(GameProjection.LocationProjection::location).toList());
        assertEquals(List.of(LEE_ADAMA), board.locations().get(2).characters());
    }

    // On the human side a human may move there, discarding a Skill Card as between two ships (rule 9.10.1.1), and a
    // Cylon may not.
    @Test
    void onTheHumanSideAHumanMovesThereWithADiscard() {
        start(EARTH, all(setUp(LEE_ADAMA), placed(HUMAN), give(1, REPAIR_CARD), single(new MovementStepEvent()),
                CYLONS_WIN));

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        assertThrows(Exception.class, () -> engine.submit(1, new MoveEvent(1, DATASTREAM, null)));
        play(engine -> engine.submit(1, new MoveEvent(1, DATASTREAM, REPAIR_CARD)));

        assertEquals(DATASTREAM, game().locate(LEE_ADAMA).orElseThrow());
        assertTrue(game().player(1).skillCards().isEmpty());
    }

    // On the Cylon side a Cylon Leader who isn't Infiltrating moves there from the Cylon locations with a discard
    // (rule 9.10.1.2), and the humans may not.
    @Test
    void onTheCylonSideACylonMovesThereAndAHumanMayNot() {
        start(EARTH, all(setUp(CAPRICA_SIX), placed(CYLON), give(1, REPAIR_CARD), single(new MovementStepEvent()),
                CYLONS_WIN));
        assertFalse(CharacterMoves.mayEnter(game(), game().player(2), HYBRID_TANK));

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        play(engine -> engine.submit(1, new MoveEvent(1, HYBRID_TANK, REPAIR_CARD)));

        assertEquals(HYBRID_TANK, game().locate(CAPRICA_SIX).orElseThrow());
    }

    // Another "Cylon Civil War" turns the marker: whoever is there stays, and can't activate it any more.
    @Test
    void anotherCivilWarTurnsTheMarkerAndWhoeverIsThereStays() {
        start(EARTH, all(setUp(LEE_ADAMA), placed(HUMAN), single(new MoveCharacterEvent(LEE_ADAMA, HYBRID_TANK)),
                CYLONS_WIN));
        assertTrue(LocationEvent.canAct(game(), game().player(1), HYBRID_TANK));

        start(EARTH, all(setUp(LEE_ADAMA), placed(HUMAN), single(new MoveCharacterEvent(LEE_ADAMA, HYBRID_TANK)),
                placed(CYLON), CYLONS_WIN));

        assertEquals(CYLON, game().boards().rebelBasestar().allegiance());
        assertEquals(HYBRID_TANK, game().locate(LEE_ADAMA).orElseThrow());
        assertFalse(LocationEvent.canAct(game(), game().player(1), HYBRID_TANK));
    }

    // "Hybrid Tank" paid with the miracle token, which "The Farm" doesn't stop: it is no miracle ability (A2.3.10.1).
    // The player sees the top 5 Crisis Cards and puts them back in his order.
    @Test
    void hybridTankWithTheMiracleTokenWhileTheFarmIsInPlay() {
        start(EARTH, all(setUp(LEE_ADAMA), placed(HUMAN), single(new MoveCharacterEvent(LEE_ADAMA, HYBRID_TANK)),
                single(new KeepCrisisCardInPlayEvent(THE_FARM)), single(new ActionStepEvent()), CYLONS_WIN));
        val reversed = new ArrayList<>(HybridTankEventProcessor.top(game()));
        Collections.reverse(reversed);
        assertEquals(5, reversed.size());
        assertTrue(game().player(1).hasMiracleToken());

        act(1);
        play(engine -> engine.submit(1, new HybridTankEvent(1, null)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, ReorderTopCrisisCardsEvent.class)));
        play(engine -> engine.submit(1, new ReorderTopCrisisCardsEvent(1, reversed)));

        assertEquals(reversed, HybridTankEventProcessor.top(game()));
        assertFalse(game().player(1).hasMiracleToken());
    }

    // "Datastream" paid with a Super Crisis Card: 3 Piloting cards, two from the draw pile and one from the discard
    // pile, then the discard pile is shuffled into the deck.
    @Test
    void datastreamTakesFromTheDrawPileAndTheDiscards() {
        val discarded = new SkillCard(2, EVASIVE_MANOEUVRES);
        start(EARTH, all(setUp(LEE_ADAMA), placed(HUMAN), single(new MoveCharacterEvent(LEE_ADAMA, DATASTREAM)),
                give(1, discarded), single(new DiscardSkillCardsEvent(1, List.of(discarded))),
                single(new GiveSuperCrisisCardToPlayerEvent(1, FIGHTING_BLIND)), single(new ActionStepEvent()), CYLONS_WIN));
        val deck = game().decks().<SkillCard>deck(DeckId.of(PILOTING));
        val drawPile = deck.size();
        assertEquals(List.of(discarded), deck.discardedCards());
        val picked = List.of(deck.cards().get(0), deck.cards().get(1), discarded);

        act(1);
        play(engine -> engine.submit(1, new DatastreamEvent(1, FIGHTING_BLIND, PILOTING)));
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(1, DatastreamPickEvent.class, PICK_FROM_PILOTING)));
        play(engine -> engine.submit(1, new DatastreamPickEvent(1, picked)));

        val after = game().decks().<SkillCard>deck(DeckId.of(PILOTING));
        assertEquals(Set.copyOf(picked), Set.copyOf(game().player(1).skillCards().cards()));
        assertEquals(drawPile - 2, after.size());
        assertTrue(after.discardedCards().isEmpty());
        assertTrue(game().player(1).superCrisisCards().isEmpty());
        assertTrue(game().player(1).hasMiracleToken());
    }

    private static Followup setUp(Character first) {
        return all(
                new SelectCharacterEvent(1, first),
                new SelectCharacterEvent(2, WILLIAM_ADAMA),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                new SelectCharacterEvent(4, CHIEF_GALEN_TYROL));
    }

    private static Followup placed(Allegiance allegiance) {
        return single(new PlaceRebelBasestarEvent(allegiance));
    }

    private static Followup give(int playerNumber, SkillCard card) {
        return single(new GiveSkillCardEvent(playerNumber, card));
    }

    private void start(ObjectiveCard objective, Followup script) {
        engine = new GameEngine(4, Randomness.seeded(42), objective, new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void choose(int player, Followup option) {
        val choice = (AwaitingChoice) engine.pendingInput().orElseThrow();
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    private void act(int player) {
        choose(player, single(new PlayerDecisionEvent<>(player, ActionEvent.class)));
    }

    private Game game() {
        return (Game) engine.view();
    }

    private GameProjection projection() {
        return GameProjection.of(engine.view(), engine.pendingInput(), Viewer.observer());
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
