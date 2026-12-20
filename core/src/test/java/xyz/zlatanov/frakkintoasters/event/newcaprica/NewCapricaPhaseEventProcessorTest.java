package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_SEND_TO_BRIG;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.NEW_CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * The setup of the New Caprica phase (rule 14.2), but its step 6, which comes with new-caprica-plan.md's phase 6. Kara
 * "Starbuck" Thrace is player 1, Lee "Apollo" Adama player 2 and Gaius Baltar player 3.
 */
class NewCapricaPhaseEventProcessorTest extends EventTestHarness<NewCapricaPhaseEvent> {

    @BeforeEach
    void setUp() {
        setUpGame(Game.builder(3).objective(NEW_CAPRICA).build());
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(LEE_APOLLO_ADAMA);
        player(3).character(GAIUS_BALTAR);
        moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        moveTo(SICKBAY, LEE_APOLLO_ADAMA);
        moveTo(RESEARCH_LAB, GAIUS_BALTAR);
    }

    // Steps 1 and 3: the board comes into play, Galactica leaves it, Colonial One is destroyed, and every human goes to
    // "Resistance HQ", from "Sickbay" too. Step 7 resets the jump track.
    @Test
    void theHumansGoToResistanceHq() {
        ops.galactica().increaseJumpPreparation();
        ops.galactica().increaseJumpPreparation();

        execute(new NewCapricaPhaseEvent());

        val newCaprica = game.boards().newCaprica();
        assertEquals(NewCapricaStep.OCCUPIED, newCaprica.step());
        assertTrue(game.galacticaAway());
        assertTrue(game.colonialOneDestroyed());
        assertTrue(game.inPlay(DETENTION));
        assertTrue(game.inPlay(SHIPYARD));
        for (val character : List.of(KARA_STARBUCK_THRACE, LEE_APOLLO_ADAMA, GAIUS_BALTAR)) {
            assertEquals(RESISTANCE_HQ, locate(character), character.name());
        }
        assertEquals(JumpPreparation.START, galacticaBoard.jumpPreparation());
    }

    // Step 3 and choices.md: a pilot leaves his viper in the Reserves, as at a reveal, and assault raptors go back too.
    // An unmanned viper stays in space, untouched until Galactica returns (step 2).
    @Test
    void aPilotsViperAndTheAssaultRaptorsGoBackToTheReserves() {
        val piloted = viperAt(GALACTICA_SPACE_2);
        ops.player(1).pilot(piloted.id());
        val unmanned = viperAt(GALACTICA_SPACE_4);
        val raptor = assaultRaptorAt(GALACTICA_SPACE_5_6);

        execute(new NewCapricaPhaseEvent());

        assertEquals(RESISTANCE_HQ, locate(KARA_STARBUCK_THRACE));
        val reserves = galacticaBoard.reserves().stream().map(Ship::id).collect(Collectors.toSet());
        assertTrue(reserves.containsAll(Set.of(piloted.id(), raptor.id())));
        assertEquals(GALACTICA_SPACE_4, locate(unmanned));
    }

    // Step 4: a revealed Cylon goes to "Occupation Authority"; an unrevealed one counts as a human.
    @Test
    void aRevealedCylonGoesToOccupationAuthority() {
        player(3).loyaltyCards().addOnTop(CYLON_SEND_TO_BRIG).reveal(CYLON_SEND_TO_BRIG);
        moveTo(CAPRICA, GAIUS_BALTAR);

        execute(new NewCapricaPhaseEvent());

        assertEquals(OCCUPATION_AUTHORITY, locate(GAIUS_BALTAR));
        assertEquals(RESISTANCE_HQ, locate(LEE_APOLLO_ADAMA));
    }

    // Every human leaves the "Brig" at once, so the Admiral in it stays the Admiral: he was the highest in line of all
    // humans, and all of them were in it (rule 4.4.2.3, choices.md).
    @Test
    void theBrigEmptiesAndItsTitlesStand() {
        for (val character : List.of(KARA_STARBUCK_THRACE, LEE_APOLLO_ADAMA, GAIUS_BALTAR)) {
            moveTo(BRIG, character);
        }
        ops.titles().assignAdmiral(LEE_APOLLO_ADAMA);

        execute(new NewCapricaPhaseEvent());

        assertTrue(galacticaBoard.charactersIn(BRIG).isEmpty());
        assertEquals(LEE_APOLLO_ADAMA, game.admiral());
    }

    // A "Stranded" Karl "Helo" Agathon is off the board, and stays off it (choices.md).
    @Test
    void aStrandedHeloStaysOffTheBoard() {
        ops.player(1).removeCharacter();
        player(1).character(KARL_HELO_AGATHON);

        execute(new NewCapricaPhaseEvent());

        assertTrue(game.locate(KARL_HELO_AGATHON).isEmpty());
    }

    // Step 5: the ships of the pile and of space go onto the Locked stack in a random order, each id dealt anew, so a
    // ship's id says nothing of its cargo, and who looked at ships in space forgets them.
    @Test
    void everyCivilianShipGoesOntoTheLockedStack() {
        val inSpace = List.of(civilianShipAt(GALACTICA_SPACE_1), civilianShipAt(GALACTICA_SPACE_2));
        inSpace.forEach(ship -> ops.player(2).lookAtShip(ship.id()));
        val ships = new ArrayList<>(civilianShips.cards());
        ships.addAll(inSpace);

        execute(new NewCapricaPhaseEvent());

        val locked = game.boards().newCaprica().lockedShips();
        assertEquals(ids(ships), ids(locked));
        assertEquals(cargoes(ships), cargoes(locked));
        assertTrue(civilianShips.cards().isEmpty());
        assertTrue(galacticaBoard.shipsInSpace(CivilianShip.class).isEmpty());
        assertTrue(player(2).revealedCivilianShipIds().isEmpty());
        assertTrue(game.boards().newCaprica().preparedShips().isEmpty());
    }

    // The phase begins once, and only in a New Caprica game (choices.md).
    @Test
    void thePhaseBeginsOnce() {
        ops.newCaprica().start();

        assertInvalid(new NewCapricaPhaseEvent());
    }

    @Test
    void noOtherObjectiveHasThePhase() {
        setUpGame(Game.builder(3).build());

        assertInvalid(new NewCapricaPhaseEvent());
    }

    private static List<Integer> ids(List<CivilianShip> ships) {
        return ships.stream().map(CivilianShip::id).sorted().toList();
    }

    private static List<String> cargoes(List<CivilianShip> ships) {
        return ships.stream().map(ship -> ship.fuelCost() + "/" + ship.moraleCost() + "/" + ship.populationCost()).sorted().toList();
    }
}
