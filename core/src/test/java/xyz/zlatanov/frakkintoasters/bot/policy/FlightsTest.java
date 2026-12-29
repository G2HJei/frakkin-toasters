package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

/**
 * The plan of the fighters in space: which Cylon ship or civilian ship each goes for, and what a launch or a move adds.
 */
class FlightsTest extends PolicyHarness {

    private static final int APOLLO = 4;

    @Test
    void aLaunchGoesToTheAreaNearerItsTarget() {
        civilianShipAt(GALACTICA_SPACE_1);
        raiderAt(GALACTICA_SPACE_3);

        assertTrue(flights().launch(GALACTICA_SPACE_2, false) > flights().launch(GALACTICA_SPACE_4, false));
    }

    // The activations after the launch bring the viper to the ship it was launched for, not back.
    @Test
    void aFighterGoesOnTowardTheTargetItWasLaunchedFor() {
        civilianShipAt(GALACTICA_SPACE_3);
        raiderAt(GALACTICA_SPACE_3);
        val viper = viperAt(GALACTICA_SPACE_2).id();

        assertTrue(flights().move(viper, GALACTICA_SPACE_1) > 0);
        assertTrue(flights().move(viper, GALACTICA_SPACE_4) < 0);

        ops.ship(viper).moveTo(GALACTICA_SPACE_1);
        assertTrue(flights().move(viper, GALACTICA_SPACE_3) > 0);
        assertTrue(flights().move(viper, GALACTICA_SPACE_2) < 0);
    }

    @Test
    void eachFighterGoesForAnotherTarget() {
        civilianShipAt(GALACTICA_SPACE_1);
        val first = flights().launch(GALACTICA_SPACE_2, false);
        viperAt(GALACTICA_SPACE_1);
        val second = flights().launch(GALACTICA_SPACE_2, false);
        civilianShipAt(GALACTICA_SPACE_4);
        val another = flights().launch(GALACTICA_SPACE_2, false);

        assertTrue(first > 0);
        assertEquals(0, second, 1e-9);
        assertTrue(another > 0);
    }

    @Test
    void theLastFighterOfATargetIsMissedWhenItLands() {
        civilianShipAt(GALACTICA_SPACE_1);
        val viper = viperAt(GALACTICA_SPACE_1).id();
        assertTrue(flights().land(viper) < 0);

        viperAt(GALACTICA_SPACE_1);
        assertEquals(0, flights().land(viper), 1e-9);
    }

    // The raiders are beside the ship on 4 and an area from the one on 1: Apollo, between them, goes for the first, and
    // counts it for more than an unmanned viper does.
    @Test
    void aPilotGoesForTheCivilianShipInMostDanger() {
        civilianShipAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_4);
        raiderAt(GALACTICA_SPACE_4);
        val viper = viperAt(GALACTICA_SPACE_2).id();
        val unmanned = flights().move(viper, GALACTICA_SPACE_4);
        ops.player(APOLLO).pilot(viper);

        assertTrue(flights().move(viper, GALACTICA_SPACE_4) > unmanned);
        assertTrue(flights().move(viper, GALACTICA_SPACE_4) > flights().move(viper, GALACTICA_SPACE_1));
    }

    @Test
    void theCivilianShipTheRaidersReachIsInMostDanger() {
        val far = civilianShipAt(GALACTICA_SPACE_1).id();
        val beside = civilianShipAt(GALACTICA_SPACE_4).id();
        raiderAt(GALACTICA_SPACE_4);
        val board = board();

        assertTrue(board.mostEndangered(beside));
        assertFalse(board.mostEndangered(far));
    }

    private Flights flights() {
        val situation = decide(1, ActionEvent.class);
        return new Flights(board(), situation.projection().galactica().ships());
    }

    private Board board() {
        return Board.of(decide(1, ActionEvent.class).projection(), CALM.value());
    }
}
