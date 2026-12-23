package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact.BoardingPartyAdvanced;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.event.ship.HeavyRaiderBoardsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipOnCylonFleetBoardEvent;
import xyz.zlatanov.frakkintoasters.state.ship.Centurion;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;

import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.DISABLED_HANGAR_BAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.track.BoardingParty.HUMANS_LOSE;
import static xyz.zlatanov.frakkintoasters.state.track.BoardingParty.POSITION_1;
import static xyz.zlatanov.frakkintoasters.state.track.BoardingParty.START;

class ActivateHeavyRaidersAndCenturionsEventProcessorTest extends EventTestHarness<ActivateHeavyRaidersAndCenturionsEvent> {

    HeavyRaider                            heavyRaider;
    Centurion                              centurion;
    ActivateHeavyRaidersAndCenturionsEvent event = new ActivateHeavyRaidersAndCenturionsEvent();

    @BeforeEach
    void setUp() {
        ops.galactica().setUp();
        heavyRaider = heavyRaider();
        centurion = centurion();
    }

    @Test
    void shouldMoveHeavyRaiderTowardNearestLaunchIcon() {
        place(GALACTICA_SPACE_1, heavyRaider);
        execute(event);
        assertEquals(GALACTICA_SPACE_2, locate(heavyRaider));
    }

    @Test
    void shouldAdvanceCenturionsOnBoardingPartyTrack() {
        boardGalactica(centurion);
        execute(event);
        assertEquals(POSITION_1, galacticaBoard.boardingPartyTrack().get(centurion));
    }

    @Test
    void shouldNotAdvanceAnEmptyBoardingPartyTrack() {
        place(GALACTICA_SPACE_1, heavyRaider);
        execute(event);
        assertTrue(journal.facts().stream().noneMatch(BoardingPartyAdvanced.class::isInstance));
    }

    @Test
    void shouldSpawnNewHeavyRaiderIfNoneOnBoard() {
        execute(event);
        assertShipCount(GALACTICA_SPACE_7_8, HeavyRaider.class, 1);
    }

    // "Disabled Hangar": the basestar may not launch heavy raiders (rule 11.7.3).
    @Test
    void shouldNotLaunchAHeavyRaiderFromABasestarWithADisabledHangar() {
        galacticaBoard.shipsIn(GALACTICA_SPACE_7_8, Basestar.class).getFirst().damage(DISABLED_HANGAR_BAY);

        execute(event);

        assertShipCount(GALACTICA_SPACE_7_8, HeavyRaider.class, 0);
    }

    @Test
    void shouldMoveBothHeavyRaidersAndCenturions() {
        place(GALACTICA_SPACE_1, heavyRaider);
        boardGalactica(centurion);

        execute(event);

        assertEquals(GALACTICA_SPACE_2, locate(heavyRaider));
        assertEquals(POSITION_1, galacticaBoard.boardingPartyTrack().get(centurion));
    }

    @Test
    void shouldConvertHeavyRaiderAtLaunchIconIntoCenturion() {
        place(GALACTICA_SPACE_2, heavyRaider);
        val centurionsAvailable = cylonShips.centurions().size();

        execute(event);

        assertTrue(cylonShips.heavyRaiders().contains(heavyRaider));
        val track = galacticaBoard.boardingPartyTrack();
        assertEquals(1, track.size());
        assertEquals(START, track.values().iterator().next());
        assertEquals(centurionsAvailable - 1, cylonShips.centurions().size());
    }

    @Test
    void shouldKeepHeavyRaidersIfAlLCenturionsAreOnBoards() {
        while (!cylonShips.centurions().isEmpty()) {
            boardGalactica(centurion());
        }
        place(GALACTICA_SPACE_4, heavyRaider);

        execute(event);

        assertEquals(GALACTICA_SPACE_4, locate(heavyRaider));
    }

    // The current player decides which ones aren't placed (rule 13.4), and a heavy raider that doesn't board stays.
    @Test
    void shouldAskWhichHeavyRaidersBoardWhenThereAreTooFewCenturions() {
        while (cylonShips.centurions().size() > 1) {
            boardGalactica(centurion());
        }
        place(GALACTICA_SPACE_4, heavyRaider);
        val other = heavyRaiderAt(GALACTICA_SPACE_2);

        execute(event);

        assertFollowup(one(new HeavyRaiderBoardsEvent(other.id()), new HeavyRaiderBoardsEvent(heavyRaider.id())));
        assertEquals(GALACTICA_SPACE_4, locate(heavyRaider));
        assertEquals(GALACTICA_SPACE_2, locate(other));
    }

    @Test
    void shouldFollowWithPlaceHeavyRaiderOnCylonFleetBoardAndAdvancePursuitTrack() {
        setUpGame();
        execute(new ActivateHeavyRaidersAndCenturionsEvent());
        assertFollowup(
                Followup.all(
                        new PlaceShipOnCylonFleetBoardEvent(HEAVY_RAIDER),
                        new AdvancePursuitTrackEvent()));
    }

    // A heavy raider joins the Cylon Fleet board only "if there are no heavy raiders, centurions, or basestars on the main
    // game board" (rule 11.5.3).
    @Test
    void shouldPlaceNoHeavyRaiderOnTheCylonFleetBoardWhileACenturionIsOnBoard() {
        setUpGame();
        centurion = centurion();
        boardGalactica(centurion);

        execute(new ActivateHeavyRaidersAndCenturionsEvent());

        assertEquals(POSITION_1, galacticaBoard.boardingPartyTrack().get(centurion));
    }

    // The engine's WinChecks end the game, so the processor queues nothing for it.
    @Test
    void shouldAdvanceACenturionToTheEndOfTheTrack() {
        galacticaBoard.boardGalactica(centurion)
                .advanceBoardingParty()
                .advanceBoardingParty()
                .advanceBoardingParty();

        execute(event);

        assertEquals(HUMANS_LOSE, galacticaBoard.boardingPartyTrack().get(centurion));
    }

    void boardGalactica(Centurion centurion) {
        galacticaBoard.boardGalactica(centurion);
    }

    // "Negotiation": no Cylon ship launches or activates for the rest of the turn.
    @Test
    void nothingWhileTheShipsAreHeld() {
        basestarAt(GALACTICA_SPACE_7_8);
        ops.holdCylonShips();

        execute(new ActivateHeavyRaidersAndCenturionsEvent());

        assertShipCount(GALACTICA_SPACE_7_8, HeavyRaider.class, 0);
    }
}
