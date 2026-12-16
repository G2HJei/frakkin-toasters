package xyz.zlatanov.frakkintoasters.event.location.cylon;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchShipsEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShips;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.track.Pursuit;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.DISABLED_HANGAR_BAY;
import static xyz.zlatanov.frakkintoasters.state.board.Location.CYLON_FLEET;
import static xyz.zlatanov.frakkintoasters.state.board.Location.CYLON_FLEET_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.CYLON_FLEET_SPACE;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA_SPACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.CAVIL;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;


class CylonFleetEventProcessorTest extends EventTestHarness<CylonFleetEvent> {

    @BeforeEach
    void setUpAtLocation() {
        player(1).character(CAVIL);
        moveTo(CYLON_FLEET, CAVIL);
    }

    @Test
    void shouldLaunch2RaidersAndHeavyRaiderFromSingleBasestar() {
        basestarAt(GALACTICA_SPACE_1);
        execute(new CylonFleetEvent(1, null));
        assertCylonShips(GALACTICA_SPACE_1);
    }

    @Test
    void shouldLaunch2RaidersAndHeavyRaiderFromEachBasestar() {
        basestarAt(GALACTICA_SPACE_1);
        basestarAt(GALACTICA_SPACE_2);

        execute(new CylonFleetEvent(1, null));

        assertCylonShips(GALACTICA_SPACE_1, GALACTICA_SPACE_2);
    }

    // Both launch their raiders; the current player decides which of them launches the last heavy raider (rule 11.4.2.3).
    @Test
    void theCurrentPlayerDecidesWhereTheLastHeavyRaiderGoes() {
        setUpGame(Game.builder()
                .cylonShips(CylonShips.builder().heavyRaiders(1).build())
                .build());
        setUpAtLocation();
        val one = basestarAt(GALACTICA_SPACE_1).id();
        val two = basestarAt(GALACTICA_SPACE_2).id();

        execute(new CylonFleetEvent(1, null));

        assertShipCount(GALACTICA_SPACE_1, Raider.class, 2);
        assertShipCount(GALACTICA_SPACE_2, Raider.class, 2);
        assertFollowup(one(new LaunchShipsEvent(one, HEAVY_RAIDER, 1), new LaunchShipsEvent(two, HEAVY_RAIDER, 1)));
    }

    // The launch "only applies to basestars on the main game board and in no case are ships added to the Cylon Fleet game
    // board or is the Pursuit track advanced" (rule 9.6).
    @Test
    void shouldLaunchNothingFromABasestarOnTheCylonFleetBoard() {
        basestarAt(CYLON_FLEET_SPACE_1);

        execute(new CylonFleetEvent(1, null));

        CYLON_FLEET_SPACE.locations().forEach(location -> {
            assertShipCount(location, Raider.class, 0);
            assertShipCount(location, HeavyRaider.class, 0);
        });
        GALACTICA_SPACE.locations().forEach(location -> assertShipCount(location, 0));
        assertEquals(Pursuit.START, cylonFleetBoard.pursuitTrack());
    }

    // "Disabled Hangar": the basestar launches neither raiders nor heavy raiders (rule 11.7.3).
    @Test
    void shouldNotLaunchFromABasestarWithADisabledHangar() {
        basestarAt(GALACTICA_SPACE_1).damage(DISABLED_HANGAR_BAY);

        execute(new CylonFleetEvent(1, null));

        assertShipCount(GALACTICA_SPACE_1, Raider.class, 0);
        assertShipCount(GALACTICA_SPACE_1, HeavyRaider.class, 0);
    }

    @Test
    void shouldFollowUpWithActivateRaidersEvent() {
        execute(new CylonFleetEvent(1, RAIDER));
        assertFollowup(new ActivateRaidersEvent());
    }

    @Test
    void shouldFollowUpWithActivateHeavyRaidersAndCenturionsEvent() {
        execute(new CylonFleetEvent(1, HEAVY_RAIDER));
        assertFollowup(new ActivateHeavyRaidersAndCenturionsEvent());
    }

    // The designer's ruling: "Cylon ships of one type" takes the basestars too, which attack Galactica.
    @Test
    void shouldFollowUpWithActivateCylonBasestarsEvent() {
        execute(new CylonFleetEvent(1, BASESTAR));
        assertFollowup(new ActivateCylonBasestarsEvent());
    }

    public static Stream<Arguments> invalidShipTypes() {
        return Arrays.stream(ShipType.values())
                .filter(t -> t != HEAVY_RAIDER && t != RAIDER && t != BASESTAR)
                .map(Arguments::arguments);
    }

    @ParameterizedTest
    @MethodSource("invalidShipTypes")
    void shouldAcceptOnlyValidOrEmptyTypeToActivate(ShipType invalidType) {
        assertInvalid(new CylonFleetEvent(1, invalidType));
    }

    void assertCylonShips(Location... locations) {
        for (val location : locations) {
            assertShipCount(location, Raider.class, 2);
            assertShipCount(location, HeavyRaider.class, 1);
        }
    }

    // "Negotiation": no Cylon ship launches or activates for the rest of the turn.
    // Its activations would do nothing, so the location has no action.
    @Test
    void noActionWhileTheShipsAreHeld() {
        basestarAt(GALACTICA_SPACE_1);
        ops.holdCylonShips();

        assertInvalid(new CylonFleetEvent(1, null));
    }
}
