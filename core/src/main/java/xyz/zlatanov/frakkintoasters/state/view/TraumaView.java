package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.Map;

/**
 * The trauma tokens no player holds (rule 4.5): the pool, face down and mixed, and the token on "Sickbay" and on the
 * "Brig" (rule A3.6.2). Empty under the other objectives.
 */
public interface TraumaView {

    /**
     * @return how many tokens of each kind the pool holds, every kind listed
     */
    Map<TraumaToken, Integer> pool();

    default int poolSize() {
        return pool().values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * @return the token on each location that holds one, face down
     */
    Map<Location, TraumaToken> onLocations();

    default TraumaToken on(Location location) {
        return onLocations().get(location);
    }
}
