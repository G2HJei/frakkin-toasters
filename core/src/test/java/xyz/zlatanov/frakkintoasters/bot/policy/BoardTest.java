package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_1;

class BoardTest extends PolicyHarness {

    // A raider attacks a fighter of its area before a civilian ship there.
    @Test
    void aFighterShieldsTheCivilianShipsBesideIt() {
        val raider = raiderAt(GALACTICA_SPACE_1);
        civilianShipAt(GALACTICA_SPACE_1);
        val open = board();
        val exposed = open.kill(open.ship(raider.id()).orElseThrow());

        viperAt(GALACTICA_SPACE_1);
        val shielded = board();

        assertEquals(1, open.endangeredCivilians());
        assertEquals(0, shielded.endangeredCivilians());
        assertTrue(open.arrival(GALACTICA_SPACE_1) > 0, String.valueOf(open.arrival(GALACTICA_SPACE_1)));
        assertTrue(shielded.kill(shielded.ship(raider.id()).orElseThrow()) < exposed);
    }

    @Test
    void aCivilianShipWeighsMoreAsThePopulationFalls() {
        val full = board().civilianThreat();
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 3);

        assertTrue(board().civilianThreat() > 2 * full, full + " against " + board().civilianThreat());
    }

    private Board board() {
        return Board.of(decide(1, ActionEvent.class).projection(), CALM.value());
    }
}
