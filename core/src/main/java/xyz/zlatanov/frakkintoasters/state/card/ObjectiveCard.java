package xyz.zlatanov.frakkintoasters.state.card;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * The objectives in scope (the New Caprica one is not).
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum ObjectiveCard {
    KOBOL(4, 8, null),
    EARTH(4, 10, null), // rule A2.3.1
    IONIAN_NEBULA(4, 8, 8); // rules A2.3.1, 12.4.4

    /**
     * The distance that starts the Sleeper Agent phase.
     */
    private final int sleeperAgentDistance;
    /**
     * After this distance the next jump draws no Destination Card: the End Game decides who won (rules 12.4.2, 12.4.5).
     * The Ionian Nebula's Crossroads phase comes at the same distance, so its next jump is the one after the phase
     * (rule 15.4.2).
     */
    private final int finalJumpDistance;
    /**
     * The distance that starts the Crossroads phase (rule 15), none without one.
     */
    private final Integer crossroadsDistance;
}
