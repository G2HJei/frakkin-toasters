package xyz.zlatanov.frakkintoasters.event.ally;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;

import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.BRENDAN_HOT_DOG_COSTANZA;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.LEOBEN_CONOY;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;

class DestroyShipsInAreaEventProcessorTest extends EventTestHarness<DestroyShipsInAreaEvent> {

    @Test
    void hotDogDestroysTwoRaidersOfTheArea() {
        place(GALACTICA_SPACE_1, raider(), raider(), raider(), basestar());

        execute(new DestroyShipsInAreaEvent(1, BRENDAN_HOT_DOG_COSTANZA, GALACTICA_SPACE_1));

        assertShipCount(GALACTICA_SPACE_1, Raider.class, 1);
        assertShipCount(GALACTICA_SPACE_1, 2); // the basestar stays
    }

    @Test
    void leobenDestroysEveryCylonShipOfTheArea() {
        place(GALACTICA_SPACE_1, raider(), heavyRaider(), basestar(), civilianShip());

        execute(new DestroyShipsInAreaEvent(1, LEOBEN_CONOY, GALACTICA_SPACE_1));

        assertShipCount(GALACTICA_SPACE_1, 1); // the civilian ship stays
    }

    @Test
    void anAreaWithoutTargetsIsNoAnswer() {
        place(GALACTICA_SPACE_1, raider());

        assertInvalid(new DestroyShipsInAreaEvent(1, BRENDAN_HOT_DOG_COSTANZA, GALACTICA_SPACE_2));
    }
}
