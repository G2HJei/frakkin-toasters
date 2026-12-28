package xyz.zlatanov.frakkintoasters.backend.achievement;

import lombok.val;
import xyz.zlatanov.frakkintoasters.backend.statistics.GameTable.Finished;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.state.board.Resource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A person's achievements as {@code app_user.achievements} stores them: what he earned, and what his statistics don't count
 * of what he is on his way to.
 *
 * @param awards           in the order he earned them, one per tier
 * @param cylonWinsThrough the resources that ran out in the games he won as a Cylon
 */
public record Achievements(List<Award> awards, Set<Resource> cylonWinsThrough) {

    public static final Achievements NONE = new Achievements(List.of(), Set.of());

    /**
     * @param tier   from 1
     * @param gameId the game he earned it with, which for a count may be the first one to end since there are achievements
     */
    public record Award(Achievement achievement, int tier, UUID gameId, Instant at) {
    }

    /**
     * How far a person is with an achievement.
     *
     * @param tier  the last one he earned, 0 before the first
     * @param at    when he earned that, none before the first
     * @param count what counts toward the next tier, 0 for what a single game earns
     */
    public record Standing(Achievement achievement, int tier, Instant at, int count) {
    }

    /**
     * @param statistics his, with the game's added
     */
    public Achievements with(Finished game, Statistics statistics, UUID gameId, Instant at) {
        val through = EnumSet.noneOf(Resource.class);
        through.addAll(cylonWinsThrough);
        if (game.won(Side.CYLON)) {
            through.addAll(game.games().table().ranOut().keySet());
        }
        val career = Career.of(statistics, through);
        val earned = new ArrayList<>(awards);
        for (val achievement : Achievement.values()) {
            for (int tier = tier(achievement) + 1; tier <= achievement.tier(career, game); tier++) {
                earned.add(new Award(achievement, tier, gameId, at));
            }
        }
        return new Achievements(List.copyOf(earned), through);
    }

    public List<Standing> standings(Statistics statistics) {
        val career = Career.of(statistics, cylonWinsThrough);
        return Arrays.stream(Achievement.values())
                .map(achievement -> new Standing(achievement, tier(achievement), awards.stream()
                        .filter(award -> award.achievement() == achievement)
                        .reduce((earlier, later) -> later).map(Award::at).orElse(null), achievement.count(career)))
                .toList();
    }

    /**
     * The last tier he earned of each, without the ones he didn't.
     */
    public Map<Achievement, Integer> tiers() {
        val tiers = new EnumMap<Achievement, Integer>(Achievement.class);
        awards.forEach(award -> tiers.merge(award.achievement(), award.tier(), Math::max));
        return tiers;
    }

    private int tier(Achievement achievement) {
        return tiers().getOrDefault(achievement, 0);
    }
}
