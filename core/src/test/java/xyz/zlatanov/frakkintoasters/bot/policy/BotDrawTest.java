package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotInput;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How the bot draws its answer from its policies' scores.
 */
class BotDrawTest extends PolicyHarness {

    private static final int DRAWS = 10_000;

    // Policies that each score one of the seat's options.
    private static Policy scores(int option, int score, boolean planned) {
        return new Policy() {
            @Override
            public String name() {
                return "option " + option;
            }

            @Override
            public List<Proposal> propose(Situation situation) {
                return List.of(new Proposal(new BotMove.Choose(option, null), "scored", score, planned));
            }
        };
    }

    private int[] draws(Policy... policies) {
        val input = chooseInput(1, new DrawTraumaEvent(1, 1), new DrawTraumaEvent(1, 2), new DrawTraumaEvent(1, 3),
                new DrawTraumaEvent(1, 4));
        val counts = new int[4];
        val random = new Random(7);
        for (int draw = 0; draw < DRAWS; draw++) {
            val answer = Bot.of(policies).answer(new BotInput(input.projection(), input.memory(), input.tuning(),
                    new Random(random.nextLong())));
            assertEquals(List.of(), answer.fallbacks());
            counts[((BotMove.Choose) answer.move()).option()]++;
        }
        return counts;
    }

    private static void assertShares(int[] counts, double... shares) {
        for (int option = 0; option < shares.length; option++) {
            assertEquals(shares[option], counts[option] / (double) DRAWS, 0.02, "option " + option);
        }
    }

    // 50, 30 and 20 are drawn half, three and two tenths of the times, whatever order the policies are asked in; a
    // fourth never is.
    @Test
    void theThreeHighestScoresShareTheDraw() {
        assertShares(draws(scores(3, 10, false), scores(2, 20, false), scores(0, 50, false), scores(1, 30, false)),
                0.5, 0.3, 0.2, 0);
    }

    @Test
    void aScoreOf0IsNeverDrawn() {
        assertShares(draws(scores(0, 0, false), scores(1, 1, false)), 0, 1, 0, 0);
    }

    // The highest score of an answer two policies would give counts once.
    @Test
    void anAnswerOfTwoPoliciesCountsOnce() {
        assertShares(draws(scores(0, 50, false), scores(0, 20, false), scores(1, 50, false)), 0.5, 0.5, 0, 0);
    }

    @Test
    void anAnswerItHasToGiveIsTakenWithoutADraw() {
        assertShares(draws(scores(0, 99, false), scores(1, Policy.MUST, false)), 0, 1, 0, 0);
    }

    // The action a bot moved for is taken when it is one of the three highest, and not below them.
    @Test
    void thePlannedAnswerIsTakenFromAmongTheThreeHighest() {
        assertShares(draws(scores(0, 60, false), scores(1, 50, false), scores(2, 5, true)), 0, 0, 1, 0);
        assertEquals(0, draws(scores(0, 60, false), scores(1, 50, false), scores(2, 40, false), scores(3, 5, true))[3]);
    }
}
