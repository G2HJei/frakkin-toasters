package xyz.zlatanov.frakkintoasters.bot;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;

/**
 * How a bot plays, named in its user's name ("Steady Bot 1"), so the table sees it (agents/bots.md, decisions 12 and 14).
 * The arena tells "Steady", "Bold" and "Wary" apart by how they play rather than by how often they win; "Rookie" slips,
 * and loses to "Steady" on either side.
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum BotPreset {
    STEADY(new BotTuning(0.15, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 0.95)),
    BOLD(new BotTuning(0.2, 0.4, 0.7, 1.4, 1.5, 0.7, 0.5, 0.85, 0.5, 0)),
    WARY(new BotTuning(0.1, 0.3, 1.3, 0.7, 0.7, 1.4, 0.75, Suspicion.CERTAIN, 0.8, 0)),
    // for new players: plays loosely, spends its cards early and leaves two answers in five to the default policy
    ROOKIE(new BotTuning(0.8, 0.3, 0.4, 1.0, 0.6, 0.5, 0.5, 0.9, 0.4));

    public static final BotPreset DEFAULT = STEADY;

    private final BotTuning tuning;
}
