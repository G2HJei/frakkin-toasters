package xyz.zlatanov.frakkintoasters.backend.achievement;

import lombok.val;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics;
import xyz.zlatanov.frakkintoasters.backend.statistics.Statistics.GamesPlayed;
import xyz.zlatanov.frakkintoasters.projection.GameTally.Side;
import xyz.zlatanov.frakkintoasters.projection.Totals;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * What a person's games add up to for his achievements, his practice games as any other.
 *
 * @param all              the games of every objective
 * @param practiceGames    how many of them were practice games
 * @param cylonWinsThrough the resources that ran out in the games he won as a Cylon
 */
record Career(Map<ObjectiveCard, GamesPlayed> objectives, GamesPlayed all, int practiceGames, Set<Resource> cylonWinsThrough) {

    static Career of(Statistics statistics, Set<Resource> cylonWinsThrough) {
        val objectives = new EnumMap<ObjectiveCard, GamesPlayed>(ObjectiveCard.class);
        statistics.objectives().forEach((objective, played) -> objectives.put(objective, Totals.sum(played.regular(), played.practice())));
        return new Career(objectives, objectives.values().stream().reduce(GamesPlayed.NONE, Totals::sum),
                statistics.objectives().values().stream().mapToInt(played -> played.practice().table().games()).sum(), cylonWinsThrough);
    }

    int humanWins(ObjectiveCard objective) {
        return objectives.getOrDefault(objective, GamesPlayed.NONE).results().won().getOrDefault(Side.HUMAN, 0);
    }

    int won(Side side) {
        return all.results().won().getOrDefault(side, 0);
    }

    int destroyed(ShipType ship) {
        return all.play().cylonShipsDestroyed().getOrDefault(ship, 0);
    }

    int played(SkillCardType card) {
        return all.play().skillCardsPlayed().getOrDefault(card, 0);
    }

    int turnsAs(Title title) {
        return all.play().turnsWithTitle().getOrDefault(title, 0);
    }
}
