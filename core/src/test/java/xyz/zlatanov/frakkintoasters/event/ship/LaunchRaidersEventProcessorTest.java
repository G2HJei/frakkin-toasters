package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShips;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.state.board.Location.CYLON_FLEET_SPACE_3;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_7_8;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.DISABLED_HANGAR_BAY;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.STRUCTURAL_DAMAGE;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;

class LaunchRaidersEventProcessorTest extends EventTestHarness<LaunchRaidersEvent> {

    LaunchRaidersEvent event = new LaunchRaidersEvent();

    @Test
    void shouldPlaceBasestarOnCylonFleetBoardWhenNoBasestarsOnMainBoard() {
        execute(event);
        assertFollowup(all(new PlaceShipOnCylonFleetBoardEvent(BASESTAR), new AdvancePursuitTrackEvent()));
    }

    // e.g. "Weapons Armed": with no basestar on the main game board nothing goes to the Cylon Fleet board (rule 9.6)
    @Test
    void aCardLaunchesNothingWithoutABasestar() {
        execute(LaunchRaidersEvent.fromEachBasestar(2));
    }

    @Test
    void aCardLaunchesItsCountFromEachBasestar() {
        basestarAt(GALACTICA_SPACE_7_8);

        execute(LaunchRaidersEvent.fromEachBasestar(2));

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 2);
    }

    @Test
    void shouldLaunchThreeRaidersFromBasestar() {
        basestarAt(GALACTICA_SPACE_7_8);
        execute(event);
        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 3);
    }

    @Test
    void shouldLaunchThreeRaidersFromEachOfMultipleBasestars() {
        basestarAt(GALACTICA_SPACE_7_8);
        basestarAt(GALACTICA_SPACE_1);

        execute(event);

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 3);
        assertShipCount(GALACTICA_SPACE_1, Raider.class, 3);
    }

    @Test
    void shouldStopLaunchingWhenRaiderSupplyIsExhausted() {
        setUpGame(Game.builder()
                .cylonShips(CylonShips.builder().raiders(2).build())
                .build());
        basestarAt(GALACTICA_SPACE_7_8);

        execute(event);

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 2);
    }

    // Too few for both basestars: the current player decides which raiders aren't placed (rules 11.4.2.3 and 13.4),
    // counting the one left on the Cylon Fleet board.
    @Test
    void theCurrentPlayerSharesOutTooFewRaiders() {
        setUpGame(Game.builder()
                .cylonShips(CylonShips.builder().raiders(4).build())
                .build());
        ops.cylonFleet().place(RAIDER, CYLON_FLEET_SPACE_3);
        val front = basestarAt(GALACTICA_SPACE_7_8).id();
        val behind = basestarAt(GALACTICA_SPACE_1).id();

        execute(event);

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 0);
        assertShipCount(GALACTICA_SPACE_1, Raider.class, 0);
        assertFollowup(one(
                all(new LaunchShipsEvent(behind, RAIDER, 3), new LaunchShipsEvent(front, RAIDER, 1)),
                all(new LaunchShipsEvent(behind, RAIDER, 2), new LaunchShipsEvent(front, RAIDER, 2)),
                all(new LaunchShipsEvent(behind, RAIDER, 1), new LaunchShipsEvent(front, RAIDER, 3))));
    }

    @Test
    void aSingleRaiderGoesToOneBasestarOrTheOther() {
        setUpGame(Game.builder()
                .cylonShips(CylonShips.builder().raiders(1).build())
                .build());
        val front = basestarAt(GALACTICA_SPACE_7_8).id();
        val behind = basestarAt(GALACTICA_SPACE_1).id();

        execute(event);

        assertFollowup(one(new LaunchShipsEvent(front, RAIDER, 1), new LaunchShipsEvent(behind, RAIDER, 1)));
    }

    // In one area it makes no difference which basestar launches them.
    @Test
    void basestarsInOneAreaLaunchWhatIsLeft() {
        setUpGame(Game.builder()
                .cylonShips(CylonShips.builder().raiders(4).build())
                .build());
        basestarAt(GALACTICA_SPACE_7_8);
        basestarAt(GALACTICA_SPACE_7_8);

        execute(event);

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 4);
    }

    @Test
    void shouldDoNothingWhenOnlyBasestarHasDisabledHangarBay() {
        basestarAt(GALACTICA_SPACE_7_8).damage(DISABLED_HANGAR_BAY);
        execute(event);
        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 0);
    }

    @Test
    void shouldLaunchFromHealthyBasestarButNotFromHangarDisabledOne() {
        basestarAt(GALACTICA_SPACE_7_8);
        basestarAt(GALACTICA_SPACE_1).damage(DISABLED_HANGAR_BAY);

        execute(event);

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 3);
        assertShipCount(GALACTICA_SPACE_1, Raider.class, 0);
    }

    @Test
    void shouldLaunchRaidersWhenBasestarHasOtherDamageButHangarIsFunctional() {
        basestarAt(GALACTICA_SPACE_7_8).damage(STRUCTURAL_DAMAGE);
        execute(event);
        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 3);
    }

    // "Negotiation": no Cylon ship launches or activates for the rest of the turn.
    @Test
    void nothingWhileTheShipsAreHeld() {
        basestarAt(GALACTICA_SPACE_7_8);
        ops.holdCylonShips();

        execute(new LaunchRaidersEvent());

        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 0);
    }
}
