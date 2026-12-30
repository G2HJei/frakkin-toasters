package xyz.zlatanov.frakkintoasters.bot.talk;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * How strong a card is, as far as a player may tell it. The rules allow "high" and "low" (3.2.1); choices.md says why
 * there is a "mid" and where each begins.
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum Bracket {
    LOW(0, 2),
    MID(3, 4),
    HIGH(5, 6);

    private final int least;
    private final int most;

    public static Bracket of(int strength) {
        return strength >= HIGH.least ? HIGH : strength >= MID.least ? MID : LOW;
    }
}
