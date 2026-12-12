package xyz.zlatanov.frakkintoasters.state.trauma;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * The Ionian Nebula's trauma tokens (rule 4.5). A benevolent or antagonistic token stays hidden with its holder's
 * others; a disaster is shown as it is drawn (rule 4.5.3).
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum TraumaToken {
    // 38 tokens (rule A2.5.13), 2 of them disasters ("the other" one, rule 4.5.3). The rulebook doesn't split the other
    // 36: half and half, until a count of the box says otherwise (ionian-nebula-plan.md, open question 1).
    BENEVOLENT(18),
    ANTAGONISTIC(18),
    DISASTER(2);

    private final int inBox;
}
