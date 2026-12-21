package xyz.zlatanov.frakkintoasters.state.card;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * The four objectives. New Caprica's rules are being built by {@code new-caprica-plan.md}.
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum ObjectiveCard {
    KOBOL(4, 8, null, null),
    EARTH(4, 10, null, null), // rule A2.3.1
    IONIAN_NEBULA(4, 8, 8, null), // rules A2.3.1, 12.4.4
    NEW_CAPRICA(4, null, null, 7); // rules A2.3.1, 12.4.3

    /**
     * The distance that starts the Sleeper Agent phase.
     */
    private final int     sleeperAgentDistance;
    /**
     * After this distance the next jump draws no Destination Card: the End Game decides who won (rules 12.4.2, 12.4.5).
     * The Ionian Nebula's Crossroads phase comes at the same distance, so its next jump is the one after the phase
     * (rule 15.4.2). None for New Caprica, whose game the Admiral's order to leave ends (rule 14.6).
     */
    private final Integer finalJumpDistance;
    /**
     * The distance that starts the Crossroads phase (rule 15), none without one.
     */
    private final Integer crossroadsDistance;
    /**
     * The distance that starts the New Caprica phase (rule 14), none without one.
     */
    private final Integer newCapricaDistance;
}
