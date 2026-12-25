package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The 0 to 100 score of what an answer is worth to the seat (agents/bots.md, "Scores"). The best answer of a policy
 * scores by its worth, so the policies compare; the others fall from it by how much less they are worth, the faster the
 * lower the bot's temperature. An answer worth less than passing scores 0.
 */
final class Score {

    // how many answers the bot draws from: a policy returns no more
    static final int            TOP     = 3;
    private static final int    MOST    = Policy.MUST - 1;
    // the worth, in resources at 8, that decides the game: an emptied resource, the winning jump
    private static final double DECIDES = 20;
    // the best answer's score: a third for one worth nothing, half at HALF, on toward 100
    private static final double HALF    = 0.5;
    private static final double SPREAD  = 1.5;
    // how fast a planned answer's score falls at least: the seat moved for it
    private static final double PLANNED = 0.15;

    private Score() {
    }

    /**
     * An answer weighed.
     *
     * @param worth to the seat's side, in resources at 8
     * @param pass  whether it lets the offer go: what is worth less isn't played
     */
    record Weighed(BotMove move, double worth, String reason, boolean pass, boolean planned) {

        Weighed(BotMove move, double worth, String reason) {
            this(move, worth, reason, false, false);
        }

        static Weighed pass(BotMove move) {
            return new Weighed(move, 0, "pass", true, false);
        }
    }

    /**
     * The proposal of the only answer a policy would give.
     *
     * @param worth to the seat's side, in resources at 8
     */
    static List<Proposal> only(BotMove move, String reason, double worth) {
        return List.of(new Proposal(move, reason, best(worth)));
    }

    /**
     * The highest answers with their scores, best first, those of 0 left out; the bot's temperature draws the order of
     * equal ones.
     */
    static List<Proposal> of(Situation situation, List<Weighed> weighed) {
        val mixed = new ArrayList<>(weighed);
        if (situation.tuning().temperature() > 0) {
            Collections.shuffle(mixed, situation.random());
        }
        val ranked = mixed.stream()
                .filter(answer -> !Double.isNaN(answer.worth()) && answer.worth() > Double.NEGATIVE_INFINITY)
                .sorted(Comparator.comparingDouble((Weighed answer) -> -answer.worth()))
                .toList();
        if (ranked.isEmpty()) {
            return List.of();
        }
        val passing = ranked.stream().filter(Weighed::pass).mapToDouble(Weighed::worth).max()
                .orElse(Double.NEGATIVE_INFINITY);
        val best = ranked.getFirst().worth();
        val top = best(best);
        val proposals = new ArrayList<Proposal>();
        for (val answer : ranked.subList(0, Math.min(TOP, ranked.size()))) {
            // without a temperature only the best, and the planned one near it
            val temperature = answer.planned() ? Math.max(PLANNED, situation.tuning().temperature())
                    : proposals.isEmpty() || situation.tuning().temperature() > 0 ? situation.tuning().temperature() : -1;
            val score = answer.worth() < passing || temperature < 0 ? 0
                    : (int) Math.round(top * share(temperature, best - answer.worth()));
            if (score > 0) {
                proposals.add(new Proposal(answer.move(), answer.reason(), score, answer.planned()));
            }
        }
        return proposals;
    }

    // 1 for the best answer, less by the gap of the others: at a gap of the temperature about a third
    private static double share(double temperature, double gap) {
        return gap <= 1e-9 ? 1 : Math.exp(-gap / temperature);
    }

    /**
     * The proposals without the pass where one of them is an answer that costs nothing: a free ability worth drawing is
     * never let go.
     */
    static List<Proposal> unpassed(List<Proposal> proposals, Set<BotMove> passes, Set<BotMove> free) {
        return proposals.stream().noneMatch(proposal -> free.contains(proposal.move())) ? proposals
                : proposals.stream().filter(proposal -> !passes.contains(proposal.move())).toList();
    }

    /**
     * The score of an answer worth that much and better than any other its policy weighs.
     */
    static int best(double worth) {
        if (worth >= DECIDES) {
            return Policy.MUST;
        }
        val above = Math.max(0, worth);
        return Math.clamp(Math.round(Policy.MUST * (above + HALF) / (above + SPREAD)), 1, MOST);
    }

    /**
     * A score between two others by a share from 0 to 1.
     */
    static int between(int least, int most, double share) {
        return (int) Math.round(least + (most - least) * Math.clamp(share, 0, 1));
    }
}
