package xyz.zlatanov.frakkintoasters.state.board;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum Resource {
    FUEL(8),
    FOOD(8),
    MORALE(10),
    POPULATION(12);

    public static final int MAXIMUM = 15; // rule 13.2.1

    private final int startingLevel;
}
