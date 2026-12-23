package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.event.crossroads.PlaceBattleShipsEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_5_6;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;

/**
 * A battle that begins without a jump, while the setup's basestar is still behind Galactica: one is left for the two areas
 * above it, and the current player says where it goes (rule 13.4).
 */
final class BattlePlacement {

    private BattlePlacement() {
    }

    static void placeTheLastBasestar(GameEngine engine) {
        engine.choose(engine.view().currentPlayer().number(),
                single(new PlaceBattleShipsEvent(BASESTAR, GALACTICA_SPACE_5_6, 1, null, 0)));
    }
}
