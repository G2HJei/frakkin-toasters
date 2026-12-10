package xyz.zlatanov.frakkintoasters.bot;

import java.util.List;

/**
 * @param reason    why, in a few words, for the logs and the sandbox
 * @param policy    the policy whose answer it is
 * @param fallbacks the policies that failed before it, each a bug the arena counts and the backend logs
 */
public record BotAnswer(BotMove move, String reason, String policy, List<Fallback> fallbacks) {

    public BotAnswer {
        fallbacks = List.copyOf(fallbacks);
    }

    /**
     * @param why what went wrong: it threw, or answered something the answers don't list
     */
    public record Fallback(String policy, String kind, String why) {
    }
}
