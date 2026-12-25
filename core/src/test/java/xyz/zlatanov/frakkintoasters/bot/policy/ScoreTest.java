package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Score.Weighed;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreTest extends PolicyHarness {

    private static final BotTuning WARM = new BotTuning(0.15, 0.35, 1.0, 1.0, 1.0, 1.0, 0.6, 0.65);

    private Situation situation() {
        return choose(1, new NoOpEvent(1));
    }

    private static List<Weighed> worth(double... worth) {
        return IntStream.range(0, worth.length)
                .mapToObj(at -> new Weighed(new BotMove.Choose(at, null), worth[at], "worth " + worth[at]))
                .toList();
    }

    private static List<Integer> options(List<Policy.Proposal> proposals) {
        return proposals.stream().map(proposal -> ((BotMove.Choose) proposal.move()).option()).toList();
    }

    @Test
    void theThreeHighestAreScoredBestFirst() {
        tuning = WARM;

        val proposals = Score.of(situation(), worth(0.1, 0.4, 0.3, 0.35));

        assertEquals(List.of(1, 3, 2), options(proposals));
        assertTrue(proposals.get(0).score() > proposals.get(1).score());
        assertTrue(proposals.get(1).score() > proposals.get(2).score());
        assertTrue(proposals.getFirst().score() < Policy.MUST);
    }

    @Test
    void anAnswerWorthMuchLessScoresNothing() {
        tuning = WARM;

        assertEquals(List.of(1), options(Score.of(situation(), worth(0.1, 3))));
    }

    @Test
    void whatIsWorthLessThanThePassIsntPlayed() {
        tuning = WARM;

        val proposals = Score.of(situation(), List.of(Weighed.pass(new BotMove.Choose(0, null)),
                new Weighed(new BotMove.Choose(1, null), -0.01, "a loss")));

        assertEquals(List.of(0), options(proposals));
    }

    // A free ability among the best answers takes the pass out; one that isn't worth drawing leaves it in.
    @Test
    void aFreeAnswerWorthDrawingIsNeverPassed() {
        tuning = WARM;
        val pass = new BotMove.Choose(0, null);
        val free = new BotMove.Choose(1, null);

        val drawn = Score.of(situation(), List.of(Weighed.pass(pass), new Weighed(free, 0.01, "a little")));
        assertEquals(2, drawn.size());
        assertEquals(List.of(1), options(Score.unpassed(drawn, Set.of(pass), Set.of(free))));

        val worse = Score.of(situation(), List.of(Weighed.pass(pass), new Weighed(free, -0.01, "a loss")));
        assertEquals(List.of(0), options(Score.unpassed(worse, Set.of(pass), Set.of(free))));
    }

    @Test
    void whatDecidesTheGameHasToBePlayed() {
        assertEquals(Policy.MUST, Score.of(situation(), worth(0, 25)).getFirst().score());
    }

    // Without a temperature only the best answer is left, and the one the seat moved for near it.
    @Test
    void aCalmBotKeepsTheBestAnswerAndThePlannedOne() {
        assertEquals(List.of(1), options(Score.of(situation(), worth(0.3, 0.4, 0.35))));

        assertEquals(List.of(1, 0), options(Score.of(situation(), List.of(
                new Weighed(new BotMove.Choose(0, null), 0.3, "moved for", false, true),
                new Weighed(new BotMove.Choose(1, null), 0.4, "the best")))));
    }
}
