package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.TacticalPlotEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceMissionCardAtBottomEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceMissionCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.MoveCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.PutMissionCardOnTopEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActionStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.MissionsProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.MissionCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.FAILED;
import static xyz.zlatanov.frakkintoasters.state.card.MissionOutcome.PASSED;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.EARTH;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.KOBOL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TACTICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CONSOLIDATE_POWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.REPAIR;

/**
 * Demetrius (rule 9.9) in an Earth game. Player 1 is Lee Adama and the current player, William Adama is player 2, Kara
 * "Starbuck" Thrace player 3 and Galen Tyrol player 4.
 */
class DemetriusTest {

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // On the table from the start of an Earth game, without a Mission Card; never in a Kobol game.
    @Test
    void inPlayOnlyInAnEarthGame() {
        start(KOBOL, all(setUp(), CYLONS_WIN));
        assertFalse(game().inPlay(BRIDGE));
        assertNull(projection().demetrius());
        assertNull(projection().missions());

        start(EARTH, all(setUp(), at(CAPTAINS_CABIN), CYLONS_WIN));
        assertTrue(game().inPlay(BRIDGE));
        assertEquals(List.of(BRIDGE, TACTICAL_PLOT, CAPTAINS_CABIN), projection().demetrius().stream()
                .map(GameProjection.LocationProjection::location).toList());
        assertEquals(List.of(LEE_ADAMA), projection().demetrius().get(2).characters());
        assertEquals(new MissionsProjection(null, false, null, List.of(), List.of()), projection().missions());
    }

    // A ship of its own: moving there from Galactica takes a discard (rule 10.2.1).
    @Test
    void movingThereFromGalacticaTakesADiscard() {
        val repair = new SkillCard(1, REPAIR);
        start(EARTH, all(setUp(), single(new GiveSkillCardEvent(1, repair)), single(new MovementStepEvent()), CYLONS_WIN));

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        assertThrows(Exception.class, () -> engine.submit(1, new MoveEvent(1, BRIDGE, null)));
        play(engine -> engine.submit(1, new MoveEvent(1, BRIDGE, repair)));

        assertEquals(BRIDGE, game().locate(LEE_ADAMA).orElseThrow());
    }

    // The "Bridge" draws the top Mission Card and starts its check. Nobody plays a card before it (rule 9.9.3.1), the
    // turn draws no Crisis Card, and the failed card stays on "Active Mission" until the jump.
    @Test
    void theBridgeStartsAMissionInsteadOfTheCrisis() {
        start(EARTH, all(setUp(), at(BRIDGE), top(RESCUE_HERA), single(new ActionStepEvent()),
                single(new CrisisStepEvent()), CYLONS_WIN));
        val crisisDeck = game().decks().deck(DeckId.CRISIS).size();
        val morale = game().boards().galactica().morale();
        val raptors = raptors();

        act(1);
        play(engine -> engine.submit(1, new BridgeEvent(1)));
        assertEquals(RESCUE_HERA, game().missions().active());
        assertEquals(MissionCard.RESCUE_HERA.skillCheckType(), game().activeSkillCheck().type());
        assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)));
        playInto(Map.of());

        assertEquals(FAILED, game().missions().outcome());
        assertEquals(RESCUE_HERA, game().missions().active());
        assertEquals(morale - 1, game().boards().galactica().morale());
        assertEquals(raptors - 1, raptors());
        assertTrue(game().turn().crisisDrawSkipped());
        assertTrue(game().turn().crisisCards().isEmpty());
        assertEquals(crisisDeck, game().decks().deck(DeckId.CRISIS).size());
        assertFalse(LocationEvent.canActIgnoringDamage(game(), game().player(1), BRIDGE)); // one Mission Card at a time
    }

    // A passed distance mission counts at once (rule 9.9.3.3).
    @Test
    void aPassedDistanceMissionCountsAtOnce() {
        val politics = IntStream.range(0, 5).mapToObj(i -> new SkillCard(5, CONSOLIDATE_POWER)).toList();
        start(EARTH, all(setUp(), at(BRIDGE), top(DIGGING_UP_THE_PAST),
                all(politics.stream().map(card -> new GiveSkillCardEvent(1, card)).toArray(GiveSkillCardEvent[]::new)),
                single(new ActionStepEvent()), CYLONS_WIN));

        act(1);
        play(engine -> engine.submit(1, new BridgeEvent(1)));
        playInto(Map.of(1, politics));

        assertEquals(PASSED, game().missions().outcome());
        assertEquals(1, game().distanceTraveled());
        assertEquals(new MissionsProjection(DIGGING_UP_THE_PAST, false, PASSED, List.of(), List.of()),
                projection().missions());
    }

    // "Tactical Plot": he sees the top Mission Card and puts it back on top or at the bottom.
    @Test
    void tacticalPlotPutsTheTopMissionCardAtTheBottom() {
        start(EARTH, all(setUp(), at(TACTICAL_PLOT), top(CYLON_CIVIL_WAR), single(new ActionStepEvent()), CYLONS_WIN));

        act(1);
        play(engine -> engine.submit(1, new TacticalPlotEvent(1)));
        assertWaitingFor(new AwaitingChoice(1, Set.of(
                single(new PlaceMissionCardOnTopEvent(1, CYLON_CIVIL_WAR)),
                single(new PlaceMissionCardAtBottomEvent(1, CYLON_CIVIL_WAR)))));
        play(engine -> engine.choose(1, single(new PlaceMissionCardAtBottomEvent(1, CYLON_CIVIL_WAR))));

        assertEquals(CYLON_CIVIL_WAR, game().decks().<MissionCard>deck(DeckId.MISSION).cards().getLast());
    }

    // "Captain's Cabin": everyone draws a card of the colour he names.
    @Test
    void captainsCabinGivesEveryoneACardOfTheColour() {
        start(EARTH, all(setUp(), at(CAPTAINS_CABIN), single(new ActionStepEvent()), CYLONS_WIN));

        act(1);
        play(engine -> engine.submit(1, new CaptainsCabinEvent(1, TACTICS)));

        for (val player : game().players()) {
            assertEquals(List.of(TACTICS), player.skillCards().cards().stream().map(card -> card.type().color()).toList());
        }
    }

    private static Followup setUp() {
        return all(
                new SelectCharacterEvent(1, LEE_ADAMA),
                new SelectCharacterEvent(2, WILLIAM_ADAMA),
                new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                new SelectCharacterEvent(4, CHIEF_GALEN_TYROL),
                new CreateDestinyDeckEvent());
    }

    private static Followup at(xyz.zlatanov.frakkintoasters.state.board.Location location) {
        return single(new MoveCharacterEvent(LEE_ADAMA, location));
    }

    private static Followup top(MissionCard card) {
        return single(new PutMissionCardOnTopEvent(card));
    }

    // Each player adds the cards the test gave him, from the left of the current player (rule 10.3.1); nobody plays an
    // interrupt card.
    private void playInto(Map<Integer, List<SkillCard>> cards) {
        for (val player : List.of(2, 3, 4, 1)) {
            assertWaitingFor(new AwaitingDecision(new PlayerDecisionEvent<>(player, PlayCardsIntoSkillCheckEvent.class)));
            play(engine -> engine.submit(player, new PlayCardsIntoSkillCheckEvent(player, cards.getOrDefault(player, List.of()))));
        }
        while (engine.pendingInput().flatMap(input -> input.players().stream().findFirst()).orElse(null) instanceof Integer player
                && engine.pendingInput(player).orElseThrow() instanceof AwaitingDecision(var decision)
                && decision.action() == PlayInterruptCardEvent.class) {
            play(engine -> engine.submit(player, PlayInterruptCardEvent.pass(player)));
        }
    }

    // The script stands in for StartGameEvent, so it shuffles the Mission deck itself.
    private void start(ObjectiveCard objective, Followup script) {
        val setUp = objective == EARTH ? all(single(new SetUpEarthEvent()), script) : script;
        engine = new GameEngine(4, Randomness.seeded(42), objective, new ScriptEvent(setUp));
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

    private long raptors() {
        return game().boards().galactica().reserves().stream().filter(Raptor.class::isInstance).count();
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
