package xyz.zlatanov.frakkintoasters.engine.answer;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * An answer with a part to pick, such as the cards of a discard: too many ways to list each one.
 */
public record ShapedAnswer(Event example, Pick pick) {

    /**
     * The example with the pick's elements at these positions, in this order, as the codec builds a client's input. A
     * rule that reads the picked cards themselves may still refuse it (one Reckless card), so it is an answer to judge
     * again, as a client's is.
     *
     * @return {@code null} when the positions don't fit the pick (a position twice or out of it, a count outside
     * {@code min} to {@code max}) or the record refuses the values
     */
    public Event fill(List<Integer> positions) {
        val elements = pick.elements();
        if (positions.stream().anyMatch(position -> position == null || position < 0 || position >= elements.size())
                || new HashSet<>(positions).size() != positions.size()) {
            return null;
        }
        val components = example.getClass().getRecordComponents();
        val index = indexOf(components, pick.component());
        val type = components[index].getType();
        final Object value;
        if (!Collection.class.isAssignableFrom(type)) {
            if (positions.size() != 1) {
                return null;
            }
            value = elements.get(positions.getFirst());
        } else {
            if (positions.size() < pick.min() || positions.size() > pick.max()) {
                return null;
            }
            List<Object> picked = positions.stream().map(position -> (Object) elements.get(position)).toList();
            value = type == Set.class ? new LinkedHashSet<>(picked) : picked;
        }
        return with(components, index, value);
    }

    private static int indexOf(RecordComponent[] components, String name) {
        for (int i = 0; i < components.length; i++) {
            if (components[i].getName().equals(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("No " + name + " in " + Arrays.toString(components));
    }

    private Event with(RecordComponent[] components, int index, Object value) {
        val values = new Object[components.length];
        try {
            for (int i = 0; i < components.length; i++) {
                val accessor = components[i].getAccessor();
                accessor.setAccessible(true);
                values[i] = i == index ? value : accessor.invoke(example);
            }
            val constructor = example.getClass().getDeclaredConstructor(Arrays.stream(components)
                    .map(RecordComponent::getType)
                    .toArray(Class<?>[]::new));
            constructor.setAccessible(true);
            return (Event) constructor.newInstance(values);
        } catch (InvocationTargetException refused) {
            return null;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Can't build a " + example.getClass().getSimpleName(), e);
        }
    }
}
