package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotPreset;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;

import java.util.Arrays;
import java.util.Locale;

/**
 * Who plays a side in the arena: a preset of the full bot, the default policy alone ({@code default}), or the fuzzer's
 * random answers ({@code random}).
 *
 * @param bot    {@code null} for the fuzzer
 * @param tuning the preset's tuning, with the run's overrides ({@link ArenaTuning})
 */
record ArenaPlayer(String name, Bot bot, BotTuning tuning) {

    static final String DEFAULT = "default";
    static final String RANDOM  = "random";

    static ArenaPlayer parse(String name, String overrides) {
        val lower = name.strip().toLowerCase(Locale.ROOT);
        if (lower.equals(DEFAULT)) {
            return new ArenaPlayer(DEFAULT, Bot.plain(), ArenaTuning.apply(BotPreset.DEFAULT.tuning(), overrides));
        }
        if (lower.equals(RANDOM)) {
            return new ArenaPlayer(RANDOM, null, BotPreset.DEFAULT.tuning());
        }
        val preset = Arrays.stream(BotPreset.values())
                .filter(candidate -> candidate.name().equalsIgnoreCase(lower))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("A side takes a preset ("
                        + Arrays.toString(BotPreset.values()).toLowerCase(Locale.ROOT) + "), default or random: " + name));
        return new ArenaPlayer(lower, Bot.standard(), ArenaTuning.apply(preset.tuning(), overrides));
    }
}
