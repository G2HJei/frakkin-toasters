package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShips;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;

import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_7_8;
import static xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage.DISABLED_HANGAR_BAY;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;

class LaunchShipsEventProcessorTest extends EventTestHarness<LaunchShipsEvent> {

    @Test
    void onlyTheNamedBasestarLaunches() {
        basestarAt(GALACTICA_SPACE_7_8);
        val basestar = basestarAt(GALACTICA_SPACE_1);

        execute(new LaunchShipsEvent(basestar.id(), RAIDER, 2));

        assertShipCount(GALACTICA_SPACE_1, Raider.class, 2);
        assertShipCount(GALACTICA_SPACE_7_8, Raider.class, 0);
    }

    @Test
    void itLaunchesAHeavyRaider() {
        val basestar = basestarAt(GALACTICA_SPACE_1);

        execute(new LaunchShipsEvent(basestar.id(), HEAVY_RAIDER, 1));

        assertShipCount(GALACTICA_SPACE_1, HeavyRaider.class, 1);
    }

    @Test
    void noMoreThanAreLeft() {
        setUpGame(Game.builder()
                .cylonShips(CylonShips.builder().raiders(1).build())
                .build());
        val basestar = basestarAt(GALACTICA_SPACE_1);

        assertInvalid(new LaunchShipsEvent(basestar.id(), RAIDER, 2));
    }

    @Test
    void onlyCylonShips() {
        assertInvalid(new LaunchShipsEvent(basestarAt(GALACTICA_SPACE_1).id(), VIPER, 1));
    }

    @Test
    void onlyFromABasestar() {
        assertInvalid(new LaunchShipsEvent(raiderAt(GALACTICA_SPACE_1).id(), RAIDER, 1));
    }

    @Test
    void notFromADisabledHangar() {
        val basestar = basestarAt(GALACTICA_SPACE_1);
        basestar.damage(DISABLED_HANGAR_BAY);

        assertInvalid(new LaunchShipsEvent(basestar.id(), RAIDER, 1));
    }
}
