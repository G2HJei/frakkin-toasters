package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import java.util.List;

public interface NewCapricaBoardView extends BoardView {

    /**
     * @return the phase's step, null until the New Caprica phase begins (rule 14.2)
     */
    NewCapricaStep step();

    default boolean inPlay() {
        return step() != null;
    }

    /**
     * @return the "Locked Civilian Ships" stack, top first (rule 14.2 step 5)
     */
    List<CivilianShip> lockedShips();

    /**
     * @return the "Prepared Civilian Ships" stack, top first (rule 14.3.1)
     */
    List<CivilianShip> preparedShips();
}
