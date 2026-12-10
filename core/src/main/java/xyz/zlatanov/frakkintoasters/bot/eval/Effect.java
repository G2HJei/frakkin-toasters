package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.val;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

/**
 * What an outcome does to the game: the change of each {@link Measure}, averaged over a die roll where it has one.
 */
public final class Effect {

    public static final Effect NONE = new Effect(new double[Measure.values().length]);

    private static final double EPSILON = 0.0005;

    private final double[] deltas;

    private Effect(double[] deltas) {
        this.deltas = deltas;
    }

    public static Effect of(Map<Measure, ? extends Number> deltas) {
        val values = new double[Measure.values().length];
        deltas.forEach((measure, delta) -> values[measure.ordinal()] = delta.doubleValue());
        return new Effect(values);
    }

    public double get(Measure measure) {
        return deltas[measure.ordinal()];
    }

    public Effect plus(Effect other) {
        val values = deltas.clone();
        for (int i = 0; i < values.length; i++) {
            values[i] += other.deltas[i];
        }
        return new Effect(values);
    }

    public Effect times(double factor) {
        val values = deltas.clone();
        for (int i = 0; i < values.length; i++) {
            values[i] *= factor;
        }
        return new Effect(values);
    }

    /**
     * The same effect with one measure's change scaled.
     */
    public Effect scaled(Measure measure, double factor) {
        val values = deltas.clone();
        values[measure.ordinal()] *= factor;
        return new Effect(values);
    }

    public boolean isNone() {
        return Arrays.stream(deltas).allMatch(delta -> Math.abs(delta) < EPSILON);
    }

    /**
     * As {@code effects.txt} holds it: "FOOD -1, MORALE -0.5", the measures that change in their order, or "-".
     */
    @Override
    public String toString() {
        val parts = new ArrayList<String>();
        for (val measure : Measure.values()) {
            val delta = get(measure);
            if (Math.abs(delta) >= EPSILON) {
                parts.add(measure.name() + " " + number(delta));
            }
        }
        return parts.isEmpty() ? "-" : String.join(", ", parts);
    }

    public static Effect parse(String text) {
        val values = new double[Measure.values().length];
        if (!text.isBlank() && !text.strip().equals("-")) {
            for (val part : text.split(",")) {
                val words = part.strip().split(" ");
                values[Measure.valueOf(words[0]).ordinal()] = Double.parseDouble(words[1]);
            }
        }
        return new Effect(values);
    }

    private static String number(double value) {
        val text = String.format(Locale.ROOT, "%.3f", value);
        return text.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Effect effect && toString().equals(effect.toString());
    }

    @Override
    public int hashCode() {
        return toString().hashCode();
    }
}
