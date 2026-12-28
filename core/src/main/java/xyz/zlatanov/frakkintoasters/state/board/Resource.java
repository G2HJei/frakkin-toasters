package xyz.zlatanov.frakkintoasters.state.board;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum Resource {
    FUEL(8, 4),
    FOOD(8, 4),
    MORALE(10, 5),
    POPULATION(12, 6);

    public static final int MAXIMUM = 15; // rule 13.2.1

    private final int startingLevel;
    // the highest level of its dial's red zone
    private final int redZone;
}
