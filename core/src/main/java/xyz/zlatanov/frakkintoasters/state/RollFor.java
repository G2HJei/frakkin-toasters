package xyz.zlatanov.frakkintoasters.state;

import lombok.val;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntFunction;

import static xyz.zlatanov.frakkintoasters.state.DieRoll.HIGHEST;
import static xyz.zlatanov.frakkintoasters.state.DieRoll.LOWEST;

/**
 * What a die roll decides.
 *
 * @param steps the lowest result of each outcome after the first, ascending: a raider's attack on a viper is [5, 8]
 *              (damaged, destroyed). null where the roll's result processor doesn't say, so any result may count
 */
public record RollFor(RollKind kind, List<Integer> steps) {

    public static final RollFor OTHER = new RollFor(RollKind.OTHER, null);

    public RollFor {
        steps = steps == null ? null : List.copyOf(steps);
    }

    /**
     * @param outcomeAt what the roll does at a result, as its result processor decides it, so the steps can't say other
     */
    public static RollFor of(RollKind kind, IntFunction<?> outcomeAt) {
        val steps = new ArrayList<Integer>();
        for (int result = LOWEST + 1; result <= HIGHEST; result++) {
            if (!Objects.equals(outcomeAt.apply(result), outcomeAt.apply(result - 1))) {
                steps.add(result);
            }
        }
        return new RollFor(kind, steps);
    }
}
