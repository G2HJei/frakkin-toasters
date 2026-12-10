package xyz.zlatanov.frakkintoasters.bot.policy;

import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;

import java.util.Optional;

/**
 * The play of one kind of decision. It scores the listed answers and returns the best; whatever it returns is checked
 * against them again, and one that isn't listed or a throw falls back to the default policy.
 */
public interface Policy {

    String name();

    /**
     * @return empty where the policy has nothing to say: the next one decides
     */
    Optional<Proposal> propose(Situation situation);

    /**
     * @param reason why, in a few words: "pass", "the most suspicious", ...
     */
    record Proposal(BotMove move, String reason) {
    }
}
