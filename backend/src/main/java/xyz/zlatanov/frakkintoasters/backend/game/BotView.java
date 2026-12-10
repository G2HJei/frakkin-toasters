package xyz.zlatanov.frakkintoasters.backend.game;

import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;

/**
 * What a bot's seat sees, as its player's connection would: the token to answer with, the game, and the log from where
 * the bot left off.
 *
 * @param from     where the log starts: the sequence asked for, or 0 when an undo replaced entries before it
 * @param sequence where the log ends
 * @param played   the journal's played size, which the bot's randomness takes
 * @param seed     the game's seed, or a number from its id
 * @param epoch    the session's {@link GameSession#epoch()}, which the next look names with the sequence it reached
 */
public record BotView(String token, GameProjection game, LiveUpdateProjection log, int from, int sequence, int played,
                      long seed, long epoch) {
}
