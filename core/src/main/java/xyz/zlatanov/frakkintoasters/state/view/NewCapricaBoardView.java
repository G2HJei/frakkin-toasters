package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.state.board.Location.BREEDERS_CANYON;
import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SHIPYARD;

public interface NewCapricaBoardView extends BoardView {

    // along the board's bottom: a token activated on the last one leaves the board (rule 8.6.1.2)
    List<Location> OCCUPATION_TRACK  = List.of(OCCUPATION_AUTHORITY, BREEDERS_CANYON, SHIPYARD);
    // rule A2.5.11
    int            OCCUPATION_FORCES = 4;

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

    /**
     * @return how many occupation forces stand on the location
     */
    int occupationForces(Location location);

    default int occupationForcesInPlay() {
        return OCCUPATION_TRACK.stream().mapToInt(this::occupationForces).sum();
    }

    default int occupationForcesInSupply() {
        return OCCUPATION_FORCES - occupationForcesInPlay();
    }

    /**
     * @return the ship that is destroyed when an effect destroys one of the stacks: the top Locked one, else the top
     * Prepared one (rule 8.6.1.2)
     */
    default Optional<CivilianShip> nextShipLost() {
        return Stream.concat(lockedShips().stream(), preparedShips().stream()).findFirst();
    }
}
