package xyz.zlatanov.frakkintoasters.projection;

import lombok.val;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adds up records of counts: ints, maps of ints and records of those. A new count needs no code to be added up.
 */
public final class Totals {

    private static final Map<Class<?>, Shape> SHAPES = new ConcurrentHashMap<>();

    private record Shape(Constructor<?> constructor, Method[] accessors) {
    }

    private Totals() {
    }

    @SuppressWarnings("unchecked")
    public static <T extends Record> T sum(T one, T other) {
        val shape = SHAPES.computeIfAbsent(one.getClass(), Totals::shapeOf);
        try {
            val sums = new Object[shape.accessors().length];
            for (int i = 0; i < sums.length; i++) {
                val accessor = shape.accessors()[i];
                sums[i] = add(accessor.invoke(one), accessor.invoke(other));
            }
            return (T) shape.constructor().newInstance(sums);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Can't add up a " + one.getClass().getSimpleName(), e);
        }
    }

    /**
     * @return the counts in the order of their keys, none for null
     */
    public static <K> Map<K, Integer> counts(Map<K, Integer> counts) {
        return counts == null || counts.isEmpty() ? Map.of() : Collections.unmodifiableMap(new TreeMap<>(counts));
    }

    private static Object add(Object one, Object other) {
        return switch (one) {
            case Integer number -> number + (Integer) other;
            case Map<?, ?> counts -> addCounts(counts, (Map<?, ?>) other);
            case Record totals -> sum(totals, (Record) other);
            default -> throw new IllegalStateException("Not a count: " + one);
        };
    }

    private static Map<?, ?> addCounts(Map<?, ?> one, Map<?, ?> other) {
        if (other.isEmpty()) {
            return one;
        }
        if (one.isEmpty()) {
            return other;
        }
        val sums = new TreeMap<Object, Object>(one);
        other.forEach((key, count) -> sums.merge(key, count, Totals::add));
        return Collections.unmodifiableMap(sums);
    }

    private static Shape shapeOf(Class<?> type) {
        val components = type.getRecordComponents();
        try {
            val constructor = type.getDeclaredConstructor(Arrays.stream(components).map(RecordComponent::getType).toArray(Class[]::new));
            constructor.setAccessible(true);
            val accessors = Arrays.stream(components).map(RecordComponent::getAccessor).toArray(Method[]::new);
            Arrays.stream(accessors).forEach(accessor -> accessor.setAccessible(true));
            return new Shape(constructor, accessors);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
