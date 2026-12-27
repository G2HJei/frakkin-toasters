package xyz.zlatanov.frakkintoasters.projection;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a finished game adds to the statistics of who played it, read in the same walk as its report.
 *
 * @param game  the same for everyone at the table
 * @param seats how the game ended for each player number, for whoever held the seat then
 * @param play  what each holder did, by his id ({@link SeatHolders})
 */
public record GameTally(GameReport report,
                        GameFigures game,
                        Map<Integer, SeatFigures> seats,
                        Map<Long, PlayerStatistics> play) {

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
     */
    @Builder
    public record GameFigures(int games,
                              int humanWins,
                              int distance,
                              Map<Integer, Integer> lengths,
                              Map<Integer, Integer> cylonsAtStart,
                              Map<Integer, Integer> humanWinsByCylonsAtStart,
                              int loneCylonGames,
                              int loneCylonWins,
                              int comebacks,
                              int lostOnGoals) {

        public static final GameFigures NONE = builder().build();

        public GameFigures {
            lengths = Totals.counts(lengths);
            cylonsAtStart = Totals.counts(cylonsAtStart);
            humanWinsByCylonsAtStart = Totals.counts(humanWinsByCylonsAtStart);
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
     */
    @Builder
    public record SeatFigures(Map<Side, Integer> won,
                              Map<Side, Integer> lost,
                              int wonUnrevealed,
                              int loneCylonWins,
                              Map<Character, Integer> wonWith,
                              int comebacks,
                              int lostOnGoals) {

        public static final SeatFigures NONE = builder().build();

        public SeatFigures {
            won = Totals.counts(won);
            lost = Totals.counts(lost);
            wonWith = Totals.counts(wonWith);
        }
    }

    public enum Side {
        HUMAN,
        CYLON,
        CYLON_LEADER
    }
}
