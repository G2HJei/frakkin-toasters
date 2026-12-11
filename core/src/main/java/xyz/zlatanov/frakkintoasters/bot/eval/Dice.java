package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.RollKind;

import java.util.List;

/**
 * The eight-sided die as a roll's label shows it: its steps are the lowest result of each outcome after the first, so
 * the outcome of a result is the number of steps it reaches (rule 13.1: a result counts from 1 to 8 after every
 * modifier).
 */
public final class Dice {

    public static final int FACES = 8;

    private Dice() {
    }

    public static int clamp(int result) {
        return Math.clamp(result, 1, FACES);
    }

    /**
     * The outcome a result reaches, 0 for the first; 0 for a roll without steps.
     */
    public static int outcome(List<Integer> steps, int result) {
        if (steps == null) {
            return 0;
        }
        val clamped = clamp(result);
        return (int) steps.stream().filter(step -> clamped >= step).count();
    }

    /**
     * The outcome a roll still to come reaches on the average, with the modifier added to each face.
     */
    public static double expected(List<Integer> steps, int modifier) {
        double total = 0;
        for (int face = 1; face <= FACES; face++) {
            total += outcome(steps, face + modifier);
        }
        return total / FACES;
    }

    /**
     * What a roll still to come is worth on the average, with the modifier added to each face.
     *
     * @param values what each outcome is worth, from the first
     */
    public static double expected(List<Integer> steps, double[] values, int modifier) {
        double total = 0;
        for (int face = 1; face <= FACES; face++) {
            total += values[outcome(steps, face + modifier)];
        }
        return total / FACES;
    }

    /**
     * Whether a higher outcome is better for the humans (1), worse (-1), or neither (0): a Cylon ship's attack hits
     * more on a high roll, a human's on a high roll too.
     */
    public static int forHumans(RollKind kind) {
        return switch (kind) {
            case RAIDER_ATTACK, BASESTAR_ATTACK -> -1;
            case CYLON_FLEET_PLACEMENT -> 0;
            case ATTACK_ON_RAIDER, ATTACK_ON_HEAVY_RAIDER, ATTACK_ON_BASESTAR, OTHER -> 1;
        };
    }
}
