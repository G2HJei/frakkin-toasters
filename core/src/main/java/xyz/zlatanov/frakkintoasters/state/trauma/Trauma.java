package xyz.zlatanov.frakkintoasters.state.trauma;

import xyz.zlatanov.frakkintoasters.state.Mutates;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.view.TraumaView;

import java.util.EnumMap;
import java.util.Map;

/**
 * A bag, not a deck: a draw takes a random token by the counts, and its fact names it, so mixing a token back in needs
 * nothing more (rules 4.5.1, 4.5.3).
 */
public class Trauma implements TraumaView {

    private final EnumMap<TraumaToken, Integer>  pool        = new EnumMap<>(TraumaToken.class);
    private final EnumMap<Location, TraumaToken> onLocations = new EnumMap<>(Location.class);

    public Trauma() {
        for (TraumaToken token : TraumaToken.values()) {
            pool.put(token, 0);
        }
    }

    @Override
    public Map<TraumaToken, Integer> pool() {
        return new EnumMap<>(pool);
    }

    @Override
    public Map<Location, TraumaToken> onLocations() {
        return onLocations.isEmpty() ? Map.of() : new EnumMap<>(onLocations);
    }

    @Mutates
    public void addToPool(TraumaToken token, int count) {
        pool.merge(token, count, Integer::sum);
    }

    // the Trial's step 6 (rule 15.4.1): the pool out of the game
    @Mutates
    public void emptyPool() {
        pool.replaceAll((token, count) -> 0);
    }

    @Mutates
    public void takeFromPool(TraumaToken token) {
        if (pool.get(token) == 0) {
            throw new FrakCallTheAdmiralException("No " + token + " token in the pool");
        }
        pool.merge(token, -1, Integer::sum);
    }

    @Mutates
    public void placeOn(Location location, TraumaToken token) {
        if (onLocations.containsKey(location)) {
            throw new FrakCallTheAdmiralException("A trauma token lies on " + location + " already");
        }
        onLocations.put(location, token);
    }

    @Mutates
    public TraumaToken takeFrom(Location location) {
        TraumaToken token = onLocations.remove(location);
        if (token == null) {
            throw new FrakCallTheAdmiralException("No trauma token on " + location);
        }
        return token;
    }
}
