package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;

/**
 * A side's tuning moved by hand for a run, the arena's coordinate search over the weights:
 * {@code helpRate=0.5,value.cliff=30,suspicion.sabotage=0.3} sets those components of the preset's {@link BotTuning}, a
 * dotted name reaching into its {@code value} and {@code suspicion} weights.
 */
public final class ArenaTuning {

    private ArenaTuning() {
    }

    public static BotTuning apply(BotTuning tuning, String overrides) {
        if (overrides == null || overrides.isBlank()) {
            return tuning;
        }
        Object tuned = tuning;
        for (val override : overrides.split(",")) {
            val parts = override.split("=", 2);
            if (parts.length != 2) {
                throw new IllegalArgumentException("A tuning override is name=value: " + override);
            }
            tuned = with(tuned, parts[0].strip(), parts[1].strip());
        }
        return (BotTuning) tuned;
    }

    private static Object with(Object record, String path, String value) {
        val dot = path.indexOf('.');
        val name = dot < 0 ? path : path.substring(0, dot);
        val components = record.getClass().getRecordComponents();
        val values = new Object[components.length];
        var found = false;
        for (int i = 0; i < components.length; i++) {
            values[i] = read(record, components[i]);
            if (components[i].getName().equals(name)) {
                values[i] = dot < 0 ? parse(components[i].getType(), value) : with(values[i], path.substring(dot + 1), value);
                found = true;
            }
        }
        if (!found) {
            throw new IllegalArgumentException(record.getClass().getSimpleName() + " has no " + name + ": "
                    + Arrays.stream(components).map(RecordComponent::getName).toList());
        }
        try {
            val constructor = record.getClass().getDeclaredConstructor(Arrays.stream(components)
                    .map(RecordComponent::getType).toArray(Class<?>[]::new));
            return constructor.newInstance(values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object read(Object record, RecordComponent component) {
        try {
            return component.getAccessor().invoke(record);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object parse(Class<?> type, String value) {
        if (type == double.class) {
            return Double.parseDouble(value);
        }
        if (type == int.class) {
            return Integer.parseInt(value);
        }
        throw new IllegalArgumentException("Only numbers are tuned, not a " + type.getSimpleName());
    }
}
