package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;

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
        assertTrue(open.danger(GALACTICA_SPACE_1, 0, 0) > shielded.danger(GALACTICA_SPACE_1, 0, 0));
        assertTrue(shielded.kill(shielded.ship(raider.id()).orElseThrow()) < exposed);
    }

    @Test
    void aCivilianShipWeighsMoreAsThePopulationFalls() {
        val full = board().civilianThreat();
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 3);

        assertTrue(board().civilianThreat() > 2 * full, full + " against " + board().civilianThreat());
    }

    // A raider next to a civilian ship moves in on one activation and destroys it on the next: an escort is worth less
    // than with the raider beside it, more than with no Cylon ship in space, where the next ones may still come for it.
    @Test
    void anEscortIsWorthTheDangerTheCivilianShipIsIn() {
        val ship = civilianShipAt(GALACTICA_SPACE_1);
        val alone = escort(ship.id());
        raiderAt(GALACTICA_SPACE_2);
        val near = escort(ship.id());
        raiderAt(GALACTICA_SPACE_1);
        val beside = escort(ship.id());

        assertTrue(alone > 0 && near > alone && beside > near, alone + ", " + near + ", " + beside);
    }

    @Test
    void theBattleGoesBadlyWithManyRaidersNearTheCivilianShipsOrGalacticaDamaged() {
        assertEquals(1, board().pressure());
        civilianShipAt(GALACTICA_SPACE_1);
        for (int raider = 0; raider < 4; raider++) {
            raiderAt(GALACTICA_SPACE_2);
        }
        val raiders = board().pressure();
        galacticaBoard.damage(WEAPONS_CONTROL).damage(COMMAND).damage(COMMUNICATIONS);
        val damaged = board().pressure();
        galacticaBoard.decreasePopulation(galacticaBoard.population() - 4);
        val low = board().pressure();

        assertTrue(1 < raiders && raiders < damaged && damaged < low, raiders + ", " + damaged + ", " + low);
    }

    private double escort(int shipId) {
        val board = board();
        return board.escort(board.ship(shipId).orElseThrow());
    }

    private Board board() {
        return Board.of(decide(1, ActionEvent.class).projection(), CALM.value());
    }
}
