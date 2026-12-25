package xyz.zlatanov.frakkintoasters.bot.policy;

import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;

import java.util.List;

/**
 * The play of one kind of decision. It weighs the listed answers and scores the ones it would give from 0 to 100; the
 * bot asks every policy and draws one of the three highest scores. Whatever a policy returns is checked against the
 * answers again, and one that isn't listed or a throw leaves the policy out.
 */
public interface Policy {

    /**
     * The score of an answer that decides the game or has to be given now: the bot takes it without a draw.
     */
    int MUST = 100;

    String name();

    /**
     * @return empty where the policy has nothing to say: the others decide
     */
    List<Proposal> propose(Situation situation);

    /**
     * @param reason  why, in a few words: "pass", "the most suspicious", ...
     * @param score   0 to 100: how likely the answer is played, 0 for one that never is
     * @param planned whether it is the action the seat moved for in this turn, which it takes when it is one of the
     *                three highest
     */
    record Proposal(BotMove move, String reason, int score, boolean planned) {

        public Proposal(BotMove move, String reason, int score) {
            this(move, reason, score, false);
        }

        public static Proposal must(BotMove move, String reason) {
            return new Proposal(move, reason, MUST);
        }
    }
}
