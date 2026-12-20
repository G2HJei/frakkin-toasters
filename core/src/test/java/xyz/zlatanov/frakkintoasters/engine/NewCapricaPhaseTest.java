package xyz.zlatanov.frakkintoasters.engine;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.NewCapricaFact;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.KeepCrisisCardInPlayEvent;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ObjectiveInstructionsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.RelocateCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.SetJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.NewCapricaProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.DestinationCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EXECUTIVE_ORDER;

/**
 * The New Caprica phase (rule 14): its two triggers, its setup in place of the jump's Reset step, and the moves while
 * Galactica is away. Kara "Starbuck" Thrace is player 1 and the current player, unless a test names another character,
 * William Adama player 2 and the Admiral, Laura Roslin player 3 and the President, Galen Tyrol player 4. The fleet has
 * gone 6 distance, and the jump offers the card the test names and "Icy Moon".
 */
class NewCapricaPhaseTest {

    private static final int ADMIRAL = 2;

    private static final SkillCard ORDER = new SkillCard(2, EXECUTIVE_ORDER);

    // Only the end of the game empties the agenda, so the script ends it.
    private static final Followup CYLONS_WIN = single(new CylonsWinEvent());

    private GameEngine engine;

    // The jump to 7 distance begins the phase, whose setup resets the jump track in place of the jump's Reset step
    // (rule 14.2 step 7).
    @Test
    void theJumpToSevenBeginsThePhase() {
        start(ALGAE_PLANET);

        play(engine -> engine.choose(ADMIRAL, destination(ALGAE_PLANET)));

        assertEquals(7, game().distanceTraveled());
        assertEquals(NewCapricaStep.OCCUPIED, game().boards().newCaprica().step());
        for (val character : List.of(KARA_STARBUCK_THRACE, WILLIAM_ADAMA, LAURA_ROSLIN)) {
            assertEquals(RESISTANCE_HQ, game().locate(character).orElseThrow(), character.name());
        }
        val facts = facts();
        assertEquals(1, facts.stream().filter(BoardFact.JumpPreparationReset.class::isInstance).count());
        assertTrue(facts.indexOf(new NewCapricaFact.PhaseStarted()) < facts.indexOf(new BoardFact.JumpPreparationReset()));
    }

    // "Legendary Discovery" brings the fleet from 6 to 7 distance outside a jump: the phase begins there, and its setup
    // resets the jump track all the same (choices.md).
    @Test
    void legendaryDiscoveryBeginsThePhase() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, CYLONS_WIN);

        assertEquals(7, game().distanceTraveled());
        assertTrue(game().galacticaAway());
        assertEquals(JumpPreparation.START, game().boards().galactica().jumpPreparation());
    }

    // "Lion's Head Nebula" adds its 2 where the Reset step would have come: after the setup (rule A2.3.14.2).
    @Test
    void lionsHeadNebulaMovesTheJumpTrackAfterTheSetup() {
        start(LIONS_HEAD_NEBULA);

        play(engine -> engine.choose(ADMIRAL, destination(LIONS_HEAD_NEBULA)));

        assertEquals(9, game().distanceTraveled());
        assertEquals(JumpPreparation.POSITION_2, game().boards().galactica().jumpPreparation());
        val facts = facts();
        assertTrue(facts.indexOf(new NewCapricaFact.PhaseStarted()) < facts.lastIndexOf(new BoardFact.JumpPreparationIncreased()));
    }

    // A second distance past 7 doesn't begin it again.
    @Test
    void thePhaseBeginsOnce() {
        startAwayFromAJump(KARA_STARBUCK_THRACE,
                all(single(new SetJumpPreparationEvent(JumpPreparation.POSITION_1)),
                        all(new KeepCrisisCardInPlayEvent(SkillCheckType.LEGENDARY_DISCOVERY), new ObjectiveInstructionsEvent(7)),
                        CYLONS_WIN));

        assertEquals(8, game().distanceTraveled());
        assertEquals(1, facts().stream().filter(NewCapricaFact.PhaseStarted.class::isInstance).count());
        assertEquals(JumpPreparation.POSITION_1, game().boards().galactica().jumpPreparation());
    }

    // While Galactica is away a human moves only among New Caprica's locations, the hazardous two aside, and without a
    // discard, as they are one area (rules 9.8, 14.4.3).
    @Test
    void aHumanMovesOnlyOnNewCaprica() {
        startAwayFromAJump(KARA_STARBUCK_THRACE,
                all(single(new GiveSkillCardEvent(1, ORDER)), single(new MovementStepEvent()), CYLONS_WIN));

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        assertRefused(new MoveEvent(1, COMMAND, ORDER));
        assertRefused(new MoveEvent(1, ADMINISTRATION, ORDER));
        assertRefused(new MoveEvent(1, MEDICAL_CENTER, null));
        assertRefused(new MoveEvent(1, DETENTION, null));
        play(engine -> engine.submit(1, new MoveEvent(1, BREEDERS_CANYON, null)));

        assertEquals(BREEDERS_CANYON, game().locate(KARA_STARBUCK_THRACE).orElseThrow());
        assertEquals(List.of(ORDER), game().player(1).skillCards().cards());
    }

    // New Caprica's locations are open to the Cylons too, and while Galactica is away only they are (choices.md): a
    // Cylon Leader at "Occupation Authority" goes to the "Shipyard", not back to the "Caprica" location.
    @Test
    void aCylonMovesOnNewCapricaToo() {
        startAwayFromAJump(CAVIL, all(single(new MovementStepEvent()), CYLONS_WIN));
        assertEquals(OCCUPATION_AUTHORITY, game().locate(CAVIL).orElseThrow());

        choose(1, single(new PlayerDecisionEvent<>(1, MoveEvent.class)));
        assertRefused(new MoveEvent(1, CAPRICA, null));
        assertRefused(new MoveEvent(1, DETENTION, null));
        play(engine -> engine.submit(1, new MoveEvent(1, SHIPYARD, null)));

        assertEquals(SHIPYARD, game().locate(CAVIL).orElseThrow());
    }

    // The stacks lie face down: a player sees their sizes, the sandbox their ships (choices.md). Colonial One shows
    // destroyed.
    @Test
    void theStacksShowOnlyTheirSizes() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, all(single(new MovementStepEvent()), CYLONS_WIN));
        val locked = game().boards().newCaprica().lockedShips();

        val seen = newCaprica(Viewer.player(1));
        assertEquals(NewCapricaStep.OCCUPIED, seen.step());
        assertEquals(locked.size(), seen.lockedShips().size());
        assertNull(seen.lockedShips().ships());
        assertEquals(0, seen.preparedShips().size());
        assertEquals(LocationsArea.NEW_CAPRICA.locations().size(), seen.locations().size());
        assertEquals(locked.size(), newCaprica(Viewer.sandbox()).lockedShips().ships().size());
        assertTrue(GameProjection.of(engine.view(), engine.pendingInput(), Viewer.player(1)).galactica().colonialOneDestroyed());
    }

    // The sandbox moves a ship from stack to stack, each onto the top, and from a stack into space.
    @Test
    void theSandboxMovesShipsBetweenTheStacks() {
        startAwayFromAJump(KARA_STARBUCK_THRACE, all(single(new MovementStepEvent()), CYLONS_WIN));
        val board = game().boards().newCaprica();
        val first = board.lockedShips().get(0);
        val second = board.lockedShips().get(1);

        play(engine -> engine.inject(new RelocateCivilianShipEvent(first.id(), ShipZone.PREPARED_CIVILIAN_SHIPS, null)));
        play(engine -> engine.inject(new RelocateCivilianShipEvent(second.id(), ShipZone.PREPARED_CIVILIAN_SHIPS, null)));
        assertEquals(List.of(second, first), board.preparedShips());

        play(engine -> engine.inject(new RelocateCivilianShipEvent(second.id(), ShipZone.GALACTICA_SPACE, GALACTICA_SPACE_1)));
        assertEquals(List.of(first), board.preparedShips());
        assertEquals(List.of(second), game().boards().galactica().shipsIn(GALACTICA_SPACE_1, CivilianShip.class));
        assertThrows(InvalidActionException.class,
                () -> engine.inject(new RelocateCivilianShipEvent(first.id(), ShipZone.PREPARED_CIVILIAN_SHIPS, null)));
    }

    private void start(DestinationCard offered) {
        val script = all(setUp(KARA_STARBUCK_THRACE),
                // each jump draws two cards and the one not chosen goes to the bottom
                single(new StackDeckEvent(DESTINATION, List.of(offered, ICY_MOON))),
                single(new JumpingTheFleetEvent()),
                CYLONS_WIN);
        engine = new GameEngine(4, Randomness.seeded(42), ObjectiveCard.NEW_CAPRICA,
                new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    // "Legendary Discovery" takes the fleet from 6 to 7 distance, with the jump track at 2, then the script goes on.
    private void startAwayFromAJump(Character first, Followup then) {
        val script = all(setUp(first),
                single(new SetJumpPreparationEvent(JumpPreparation.POSITION_2)),
                all(new KeepCrisisCardInPlayEvent(SkillCheckType.LEGENDARY_DISCOVERY), new ObjectiveInstructionsEvent(6)),
                then);
        engine = new GameEngine(4, Randomness.seeded(42), ObjectiveCard.NEW_CAPRICA,
                new ScriptEvent(script));
        assertRestoresTheSameGame();
    }

    private static Followup setUp(Character first) {
        return all(
                all(new SelectCharacterEvent(1, first),
                        new SelectCharacterEvent(2, WILLIAM_ADAMA),
                        new SelectCharacterEvent(3, LAURA_ROSLIN),
                        new SelectCharacterEvent(4, CHIEF_GALEN_TYROL),
                        new DetermineNextPresidentEvent(),
                        new DetermineNextAdmiralEvent(),
                        new DetermineNextCagEvent(),
                        new CreateDestinyDeckEvent()),
                single(new SetUpGalacticaEvent()),
                all(new ReachDestinationEvent(ASTEROID_FIELD), new ReachDestinationEvent(DESOLATE_MOON)));
    }

    private static Followup destination(DestinationCard chosen) {
        return single(new ChooseDestinationEvent(ADMIRAL, chosen, List.of(ICY_MOON)));
    }

    private NewCapricaProjection newCaprica(Viewer viewer) {
        return GameProjection.of(engine.view(), engine.pendingInput(), viewer).newCaprica();
    }

    private void assertRefused(MoveEvent move) {
        assertThrows(InvalidActionException.class, () -> engine.submit(move.playerNumber(), move), move.destination().name());
    }

    private void choose(int player, Followup option) {
        val choice = (AwaitingChoice) engine.pendingInput().orElseThrow();
        assertTrue(choice.options().contains(option), choice.options().toString());
        play(engine -> engine.choose(player, option));
    }

    private List<Fact> facts() {
        return engine.journal().facts();
    }

    private Game game() {
        return (Game) engine.view();
    }

    private void play(Consumer<GameEngine> input) {
        input.accept(engine);
        assertRestoresTheSameGame();
    }

    private void assertRestoresTheSameGame() {
        val restored = GameEngine.restore(engine.journal());

        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) restored.view()));
        assertEquals(IntStream.rangeClosed(1, 4).mapToObj(engine::status).toList(),
                IntStream.rangeClosed(1, 4).mapToObj(restored::status).toList());
    }
}
