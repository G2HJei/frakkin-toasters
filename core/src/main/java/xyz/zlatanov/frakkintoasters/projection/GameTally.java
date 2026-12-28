package xyz.zlatanov.frakkintoasters.projection;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.projection.GameReport.Ending;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a finished game adds to the statistics of who played it, read in the same walk as its report.
 *
 * @param game  the same for everyone at the table
 * @param site  what only the site's statistics count of it
 * @param seats how the game ended for each player number, for whoever held the seat then
 * @param play  what each holder did, by his id ({@link SeatHolders})
 * @param feats what the statistics don't count of that, by his id too
 */
public record GameTally(GameReport report,
                        GameFigures game,
                        SiteFigures site,
                        Map<Integer, SeatFigures> seats,
                        Map<Long, PlayerStatistics> play,
                        Map<Long, Set<Feat>> feats) {

    /**
     * @return empty while the game goes on
     */
    public static Optional<GameTally> of(List<JournalEntry> journal, SeatHolders holders) {
        return new GameReporter(journal, holders).tally();
    }

    /**
     * A game, or the games it is added up from ({@link Totals}).
     *
     * @param distance      how far the fleet got, added up
     * @param lengths       the games by their turns, five at a time: the key is the last turn of the five
     * @param cylonsAtStart the games by how many players held a "You Are a Cylon" card as the first turn began. A Cylon
     *                      Leader isn't one of them
     * @param humanWinsByCylonsAtStart the ones of those that the humans won
     * @param loneCylonGames the Loyalty deck had two "You Are a Cylon" cards, and one was never dealt
     * @param loneCylonWins the ones of those that the Cylons won
     * @param comebacks     the humans won after a resource had been at 0
     * @param lostOnGoals   the humans lost to the resources that unrevealed Personal Goals took at the end
     * @param playerCounts  the games by how many played
     * @param humanWinsByPlayerCount the ones of those that the humans won
     * @param humansLostBy  the games the humans lost, by how
     * @param ranOut        the resources at 0 in the ones they lost to those, each of them where there were several
     */
    @Builder
    public record GameFigures(int games,
                              int humanWins,
                              int distance,
                              Map<Integer, Integer> lengths,
                              Map<Integer, Integer> playerCounts,
                              Map<Integer, Integer> humanWinsByPlayerCount,
                              Map<Ending, Integer> humansLostBy,
                              Map<Resource, Integer> ranOut,
                              Map<SkillCheckResult, Integer> skillChecks,
                              Map<Integer, Integer> cylonsAtStart,
                              Map<Integer, Integer> humanWinsByCylonsAtStart,
                              int loneCylonGames,
                              int loneCylonWins,
                              int comebacks,
                              int lostOnGoals) {

        public static final GameFigures NONE = builder().build();

        public GameFigures {
            lengths = Totals.counts(lengths);
            playerCounts = Totals.counts(playerCounts);
            humanWinsByPlayerCount = Totals.counts(humanWinsByPlayerCount);
            humansLostBy = Totals.counts(humansLostBy);
            ranOut = Totals.counts(ranOut);
            skillChecks = Totals.counts(skillChecks);
            cylonsAtStart = Totals.counts(cylonsAtStart);
            humanWinsByCylonsAtStart = Totals.counts(humanWinsByCylonsAtStart);
        }
    }

    /**
     * What a table did together in a game, or in the games it is added up from ({@link Totals}). Only the site counts it,
     * never a person.
     *
     * @param jumpPreparationLost   the steps the fleet token went back, the jumps' own resets aside
     * @param nukesUsed             the ones launched
     * @param destinyForChecks      what the Destiny deck's cards added to the totals of the skill checks
     * @param destinyAgainstChecks  what they took from them
     * @param condemned             whom a passed skill check of the location sent to the "Brig" or executed, but neither a
     *                              revealed Cylon nor a Cylon Leader, whom nobody has to suspect
     * @param condemnedCylons       the ones of those that were Cylons
     * @param eliminated            by the Trial, by the side they were on
     * @param shipsPrepared         the civilian ships that got from the Locked to the Prepared stack
     * @param shipsLostOnNewCaprica the civilian ships destroyed since the New Caprica phase began, in space too, and the
     *                              ones Galactica left behind
     */
    @Builder
    public record SiteFigures(Map<ShipType, Integer> shipsLost,
                              int vipersDamaged,
                              int locationsDamaged,
                              int jumpPreparationLost,
                              int nukesUsed,
                              int destinyForChecks,
                              int destinyAgainstChecks,
                              Map<Location, Integer> condemned,
                              Map<Location, Integer> condemnedCylons,
                              Map<MissionOutcome, Integer> missions,
                              Map<Side, Integer> eliminated,
                              int shipsPrepared,
                              int shipsLostOnNewCaprica,
                              int occupationForcesDestroyed) {

        public static final SiteFigures NONE = builder().build();

        public SiteFigures {
            shipsLost = Totals.counts(shipsLost);
            condemned = Totals.counts(condemned);
            condemnedCylons = Totals.counts(condemnedCylons);
            missions = Totals.counts(missions);
            eliminated = Totals.counts(eliminated);
        }
    }

    /**
     * How a game ended for a player, or the games it is added up from ({@link Totals}).
     *
     * @param wonUnrevealed as a Cylon nobody saw revealed
     * @param loneCylonWins as the only Cylon of a game with a second "You Are a Cylon" card nobody was dealt
     * @param wonWith       the character he had at the end: an executed human's is gone, and an eliminated player's
     * @param comebacks     won as a human, after a resource had been at 0
     * @param lostOnGoals   lost as a human, to the resources that unrevealed Personal Goals took at the end
     * @param eliminated    by the Trial, by the side he was on
     */
    @Builder
    public record SeatFigures(Map<Side, Integer> won,
                              Map<Side, Integer> lost,
                              int wonUnrevealed,
                              int loneCylonWins,
                              Map<Character, Integer> wonWith,
                              int comebacks,
                              int lostOnGoals,
                              Map<Side, Integer> eliminated) {

        public static final SeatFigures NONE = builder().build();

        public SeatFigures {
            won = Totals.counts(won);
            lost = Totals.counts(lost);
            wonWith = Totals.counts(wonWith);
            eliminated = Totals.counts(eliminated);
        }
    }

    public enum Side {
        HUMAN,
        CYLON,
        CYLON_LEADER
    }
}
