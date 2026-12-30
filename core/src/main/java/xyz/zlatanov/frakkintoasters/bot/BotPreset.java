package xyz.zlatanov.frakkintoasters.bot;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;

/**
 * How a bot plays, named in its user's name ("Steady Bot 1"), so the table sees it (agents/bots.md, decisions 12 and 14).
 * "Steady", "Bold" and "Wary" differ in how they play more than in how often they win, but for a "Wary" Cylon, who loses
 * more; "Rookie" slips, and loses to "Steady" on either side.
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum BotPreset {
    STEADY(new BotTuning(0.15, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 0.95)),
    BOLD(new BotTuning(0.2, 0.4, 0.7, 1.4, 1.5, 0.7, 0.5, 0.85, 0.5, 0)
            .withTalk(TalkTuning.DEFAULT.withSure(0.8).withLying(0.7).withLieFrom(1))),
    WARY(new BotTuning(0.1, 0.3, 1.3, 0.7, 0.7, 1.4, 0.75, Suspicion.CERTAIN, 0.8, 0)
            .withTalk(TalkTuning.DEFAULT.withSure(0.95).withTrusted(0.4))),
    // for new players: plays loosely, spends its cards early, believes almost anyone and leaves two answers in five to
    // the default policy
    ROOKIE(new BotTuning(0.8, 0.3, 0.4, 1.0, 0.6, 0.5, 0.5, 0.9, 0.4)
            .withTalk(TalkTuning.DEFAULT.withTrusted(0.7)));

    public static final BotPreset DEFAULT = STEADY;

    private final BotTuning tuning;
}
