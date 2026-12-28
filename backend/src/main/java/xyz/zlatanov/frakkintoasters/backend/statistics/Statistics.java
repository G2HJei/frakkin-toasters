package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.Builder;
import xyz.zlatanov.frakkintoasters.projection.GameTally.GameFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SeatFigures;
import xyz.zlatanov.frakkintoasters.projection.GameTally.SiteFigures;
import xyz.zlatanov.frakkintoasters.projection.PlayerStatistics;
import xyz.zlatanov.frakkintoasters.projection.Totals;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;

import java.util.Map;

/**
 * What the games of a person add up to, or those of the whole site: {@code app_user} and {@code site_statistics} store it
 * so, and the pages show it. Only counts, so {@link Totals} adds any two up. A sandbox counts only as one created.
 */
public record Statistics(Map<ObjectiveCard, ObjectiveStatistics> objectives) {

    public static final Statistics NONE = new Statistics(null);

    public Statistics {
        objectives = objectives == null ? Map.of() : Map.copyOf(objectives);
    }

    static Statistics of(ObjectiveCard objective, ObjectiveStatistics counted) {
        return new Statistics(Map.of(objective, counted));
    }

    public Statistics plus(Statistics other) {
        return Totals.sum(this, other);
    }

    /**
     * @param sandboxes created
     */
    public record ObjectiveStatistics(int sandboxes, GamesPlayed regular, GamesPlayed practice) {

        public ObjectiveStatistics {
            regular = regular == null ? GamesPlayed.NONE : regular;
            practice = practice == null ? GamesPlayed.NONE : practice;
        }
    }

    /**
     * @param live        the games against the clock among those played to the end: the others were by email
     * @param bots        the ones who held a seat at the end of those
     * @param left        the games he held a seat of, but not to their end, whether they had one or were abandoned
     * @param seatsFilled the seats he took over from someone
     * @param table       of the games he played to the end. The site counts each game once, with its {@code live} and
     *                    {@code bots}, and the rest for each person
     * @param results     of those games
     * @param play        while he held a seat, of a game he left too if it was won
     * @param playedIn    the games {@code play} is of, each once for a person: what a figure of his play per game is over
     * @param site        what only the site counts of its games: nothing for a person
     */
    @Builder
    public record GamesPlayed(int live, int bots, int left, int seatsFilled, GameFigures table, SeatFigures results,
                              PlayerStatistics play, int playedIn, SiteFigures site) {

        public static final GamesPlayed NONE = builder().build();

        public GamesPlayed {
            table = table == null ? GameFigures.NONE : table;
            results = results == null ? SeatFigures.NONE : results;
            play = play == null ? PlayerStatistics.NONE : play;
            site = site == null ? SiteFigures.NONE : site;
        }
    }
}
