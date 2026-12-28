package xyz.zlatanov.frakkintoasters.backend.profile;

import lombok.val;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievement;
import xyz.zlatanov.frakkintoasters.backend.achievement.Achievements.Standing;

import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * How much a person may show on his page by now. A portrait is unlocked by the achievement of its character, the time zone
 * and the bio are open from the start.
 *
 * @param achievements a slot for every 10 achievements, and the last one for all of them
 * @param statistics   a slot for every 5 games he completed
 */
public record Unlocks(Slots achievements, Slots statistics) {

    static final int ACHIEVEMENT_SLOTS     = 10;
    static final int ACHIEVEMENTS_PER_SLOT = 10;
    static final int STATISTIC_SLOTS       = 3;
    static final int GAMES_PER_SLOT        = 5;

    /**
     * @param open   how many he may fill
     * @param nextAt what the next one needs, none once all are open
     * @param have   what he has of that
     */
    public record Slots(int open, Integer nextAt, int have) {

        private static Slots of(int slots, int have, IntUnaryOperator needed) {
            val open = (int) IntStream.rangeClosed(1, slots).filter(slot -> have >= needed.applyAsInt(slot)).count();
            return new Slots(open, open < slots ? needed.applyAsInt(open + 1) : null, have);
        }
    }

    public static Unlocks of(List<Standing> standings) {
        val earned = (int) standings.stream().filter(standing -> standing.tier() > 0).count();
        val games = standings.stream()
                .filter(standing -> standing.achievement() == Achievement.CHAIN_OF_COMMAND)
                .mapToInt(Standing::count)
                .sum();
        return new Unlocks(
                Slots.of(ACHIEVEMENT_SLOTS, earned, slot -> Math.min(slot * ACHIEVEMENTS_PER_SLOT, Achievement.values().length)),
                Slots.of(STATISTIC_SLOTS, games, slot -> slot * GAMES_PER_SLOT));
    }
}
