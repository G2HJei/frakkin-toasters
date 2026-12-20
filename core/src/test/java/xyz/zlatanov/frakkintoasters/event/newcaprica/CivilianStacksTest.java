package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardCylonEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.ShipyardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Cargo;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.CivilianShipStack;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.NewCapricaProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.ShipProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_REDUCE_MORALE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;

/**
 * The Locked and the Prepared Civilian Ships (rules 14.2 to 14.5), and the "Shipyard"'s two actions on them.
 * <p>
 * Galactica is away, and three ships are Locked. Kara "Starbuck" Thrace is player 1 and the current player, William Adama,
 * player 2, is a revealed Cylon, both at the "Shipyard". Laura Roslin is player 3, at "Resistance HQ".
 */
class CivilianStacksTest extends NewCapricaHarness {

    private static final CivilianShip FIRST  = new CivilianShip(2001, 0, 0, 2);
    private static final CivilianShip SECOND = new CivilianShip(2002, 0, 1, 1);
    private static final CivilianShip THIRD  = new CivilianShip(2003, 1, 0, 1);

    @BeforeEach
    void setUp() {
        newGame(3);
        occupy();
        seats();
    }

    private void seats() {
        seat(1, KARA_STARBUCK_THRACE, SHIPYARD);
        seat(2, WILLIAM_ADAMA, SHIPYARD);
        reveal(2, CYLON_REDUCE_MORALE);
        seat(3, LAURA_ROSLIN, RESISTANCE_HQ);
        board().lock(List.of(FIRST, SECOND, THIRD));
    }

    private void inOrbit() {
        newGame(3);
        orbit();
        seats();
    }

    // "take the top ship of the "Locked Civilian Ships" stack and place it on the bottom of the "Prepared Civilian Ships"
    // stack" (rule 14.3.1)
    @Test
    void aPreparedShipGoesUnderTheOthers() {
        play(new ShipyardEvent(1, null));
        play(new ShipyardEvent(1, null));

        assertEquals(List.of(THIRD), board().lockedShips());
        assertEquals(List.of(FIRST, SECOND), board().preparedShips());
    }

    @Test
    void nothingToPrepare() {
        board().lock(List.of());

        assertRefused(new ShipyardEvent(1, null));
        assertRefused(new PrepareCivilianShipEvent(1));
    }

    // Ships are evacuated only to Galactica in orbit (rule 14.5.2).
    @Test
    void noEvacuationWhileGalacticaIsAway() {
        play(new PrepareCivilianShipEvent(1));

        assertRefused(new ShipyardEvent(1, GALACTICA_SPACE_2));
        assertRefused(new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_2));
    }

    // The top Prepared ship goes to a viper launch area, and then he may move to a Galactica location without a discard.
    @Test
    void anEvacuation() {
        inOrbit();
        assertRefused(new ShipyardEvent(1, GALACTICA_SPACE_2)); // none is Prepared
        play(new PrepareCivilianShipEvent(1));
        play(new PrepareCivilianShipEvent(1));
        assertRefused(new ShipyardEvent(1, GALACTICA_SPACE_1));

        assertEquals(all(
                single(new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_4)),
                one(new PlayerDecisionEvent<>(1, MoveToGalacticaEvent.class), new NoOpEvent(1))
        ), run(new ShipyardEvent(1, GALACTICA_SPACE_4)));
        play(new EvacuateCivilianShipEvent(1, GALACTICA_SPACE_4));

        assertEquals(List.of(FIRST), galacticaBoard.shipsIn(GALACTICA_SPACE_4, CivilianShip.class));
        assertEquals(List.of(SECOND), board().preparedShips());
        assertNull(ship(3, FIRST).cargo()); // face down, as any civilian ship in space
    }

    @Test
    void theMoveAfterAnEvacuation() {
        inOrbit();
        assertRefused(new MoveToGalacticaEvent(1, SICKBAY));
        assertRefused(new MoveToGalacticaEvent(1, BRIG));
        assertRefused(new MoveToGalacticaEvent(1, PRESS_ROOM));
        assertRefused(new MoveToGalacticaEvent(1, RESISTANCE_HQ));

        play(new MoveToGalacticaEvent(1, COMMAND));

        assertAt(COMMAND, KARA_STARBUCK_THRACE);
        assertRefused(new MoveToGalacticaEvent(1, ARMORY)); // she left New Caprica
    }

    // "destroy the top ship in the "Locked Civilian Ships" stack. If there are none, the top "Prepared" one" (rule 8.6.1.2)
    @Test
    void theLockedShipsAreLostFirstThenThePreparedOnes() {
        play(new PrepareCivilianShipEvent(1));
        play(new PrepareCivilianShipEvent(1));
        val morale = galacticaBoard.morale();
        val fuel = galacticaBoard.fuel();

        play(new DestroyStackedShipEvent());
        assertEquals(List.of(), board().lockedShips());
        assertEquals(fuel - 1, galacticaBoard.fuel());

        play(new DestroyStackedShipEvent());
        assertEquals(List.of(SECOND), board().preparedShips());
        assertEquals(morale, galacticaBoard.morale());
        play(new DestroyStackedShipEvent());
        assertEquals(morale - 1, galacticaBoard.morale());

        play(new DestroyStackedShipEvent()); // none is left
        assertEquals(3, game.removedComponents().items().stream().filter(CivilianShip.class::isInstance).count());
    }

    // "Look at the top ship of the "Locked Civilian Ships" stack, then place it on the top or bottom."
    @Test
    void aCylonLooksAtTheTopLockedShip() {
        assertEquals(one(new PlaceLockedShipEvent(2, FIRST, null), new PlaceLockedShipEvent(2, null, FIRST)),
                run(new ShipyardCylonEvent(2)));
        assertRefused(new PlaceLockedShipEvent(2, null, null));
        assertRefused(new PlaceLockedShipEvent(2, FIRST, FIRST));
        assertRefused(new PlaceLockedShipEvent(2, SECOND, null));

        play(new PlaceLockedShipEvent(2, FIRST, null));
        assertEquals(List.of(FIRST, SECOND, THIRD), board().lockedShips());
        play(new PlaceLockedShipEvent(2, null, FIRST));
        assertEquals(List.of(SECOND, THIRD, FIRST), board().lockedShips());
    }

    @Test
    void aCylonHasNothingToLookAtOnceNoShipIsLocked() {
        board().lock(List.of());

        assertRefused(new ShipyardCylonEvent(2));
    }

    // Only he knows the ship he looked at, wherever it goes: the others see how many lie in each stack (choices.md).
    @Test
    void onlyTheCylonKnowsTheShipHeSaw() {
        run(new ShipyardCylonEvent(2));
        play(new PlaceLockedShipEvent(2, null, FIRST));

        val known = List.of(new ShipProjection(FIRST.id(), ShipType.CIVILIAN, null, null,
                List.of(), new Cargo(0, 0, 2)));
        assertEquals(new CivilianShipStack(3, known, null), newCaprica(2).lockedShips());
        assertEquals(new CivilianShipStack(3, List.of(), null), newCaprica(1).lockedShips());
        assertEquals(new CivilianShipStack(3, List.of(), null), newCaprica(3).lockedShips());

        board().lock(List.of(FIRST));
        play(new PrepareCivilianShipEvent(1));
        assertEquals(known, newCaprica(2).preparedShips().known());
        assertEquals(List.of(), newCaprica(1).preparedShips().known());
    }

    @Test
    void theTokensAreOpen() {
        occupationForces(BREEDERS_CANYON, 2);

        val seen = newCaprica(3);
        assertEquals(List.of(
                new GameProjection.OccupationForces(OCCUPATION_AUTHORITY, 0),
                new GameProjection.OccupationForces(BREEDERS_CANYON, 2),
                new GameProjection.OccupationForces(SHIPYARD, 0)), seen.occupationForces());
        assertEquals(2, seen.occupationForcesInSupply());
    }

    private NewCapricaProjection newCaprica(int viewer) {
        return projection(viewer).newCaprica();
    }

    private ShipProjection ship(int viewer, CivilianShip ship) {
        return projection(viewer).galactica().ships().stream().filter(seen -> seen.id() == ship.id()).findFirst().orElseThrow();
    }

    private GameProjection projection(int viewer) {
        return GameProjection.of(game, Optional.empty(), Viewer.player(viewer));
    }
}
