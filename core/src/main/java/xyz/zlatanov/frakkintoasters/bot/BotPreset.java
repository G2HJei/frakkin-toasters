package xyz.zlatanov.frakkintoasters.bot;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * How a bot plays, named in its user's name ("Steady Bot 1"), so the table sees it (bots plan, decisions 12 and 14).
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum BotPreset {
    STEADY(new BotTuning(0.15, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 2, 0.65)),
    BOLD(new BotTuning(0.2, 0.4, 0.7, 1.4, 1.5, 0.7, 0.5, 1, 0.55)),
    WARY(new BotTuning(0.1, 0.3, 1.3, 0.7, 0.7, 1.4, 0.75, 3, 0.75)),
    // for new players: plays loosely and spends its cards early
    ROOKIE(new BotTuning(0.8, 0.3, 0.4, 1.0, 0.6, 0.5, 0.5, 2, 0.6));

    public static final BotPreset DEFAULT = STEADY;

    private final BotTuning tuning;
}
