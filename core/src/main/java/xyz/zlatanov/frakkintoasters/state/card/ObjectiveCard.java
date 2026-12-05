package xyz.zlatanov.frakkintoasters.state.card;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * The objectives in scope (the New Caprica and Ionian Nebula ones are not).
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum ObjectiveCard {
    KOBOL(4, 8),
    EARTH(4, 10); // rule A2.3.1

    /**
     * The distance that starts the Sleeper Agent phase.
     */
    private final int sleeperAgentDistance;
    /**
     * After this distance the next jump draws no Destination Card: the End Game decides who won (rules 12.4.2, 12.4.5).
     */
    private final int finalJumpDistance;
}
