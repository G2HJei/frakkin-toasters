package xyz.zlatanov.frakkintoasters.state;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.board.Resource;

import java.util.Arrays;

/**
 * What a game option adds to the level each resource starts at, or takes from it.
 */
public record ResourceModifiers(int fuel, int food, int morale, int population) {

    public static final ResourceModifiers NONE = new ResourceModifiers(0, 0, 0, 0);

    private static final int LIMIT = 4;

    public static int lowest(Resource resource) {
        return -LIMIT;
    }

    /**
     * @return at most 4, and no more than the resource's dial has room for: population starts 3 short of its end
     */
    public static int highest(Resource resource) {
        return Math.min(LIMIT, Resource.MAXIMUM - resource.startingLevel());
    }

    public int of(Resource resource) {
        return switch (resource) {
            case FUEL -> fuel;
            case FOOD -> food;
            case MORALE -> morale;
            case POPULATION -> population;
        };
    }

    public int startingLevel(Resource resource) {
        return resource.startingLevel() + of(resource);
    }

    public boolean withinLimits() {
        return Arrays.stream(Resource.values()).allMatch(resource -> {
            val modifier = of(resource);
            return modifier >= lowest(resource) && modifier <= highest(resource);
        });
    }
}
