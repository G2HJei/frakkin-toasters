package xyz.zlatanov.frakkintoasters.event;

import lombok.val;

import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.Stream;

public final class EventSources {

    private EventSources() {
    }

    public static Optional<Enum<?>> of(AnnotatedElement element) {
        val source = element.getAnnotation(Source.class);
        if (source == null) {
            return Optional.empty();
        }
        val named = Stream.<Enum<?>[]>of(source.ability(), source.skillCard(), source.crisisCard(),
                        source.location(), source.title(), source.quorumCard())
                .flatMap(Arrays::stream)
                .toList();
        if (named.size() != 1) {
            throw new IllegalStateException(element + " has to name exactly one source, not " + named);
        }
        return Optional.of(named.getFirst());
    }

    /**
     * @return the card or ability the event's player uses with it. An event that names no player can have a source too,
     * but nobody uses it: the discard "For Love" would make smaller goes on without her ability
     */
    public static Optional<Enum<?>> usedWith(Class<?> event) {
        return PlayerEvent.class.isAssignableFrom(event) ? of(event) : Optional.empty();
    }

    public static Optional<Enum<?>> of(Enum<?> constant) {
        try {
            return of(constant.getDeclaringClass().getField(constant.name()));
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("An enum constant is a field of its enum", e);
        }
    }
}
