package xyz.zlatanov.frakkintoasters.backend.game;

import xyz.zlatanov.frakkintoasters.bot.talk.Said;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;

import java.util.List;

/**
 * What a bot's seat sees, as its player's connection would: the token to answer with, the game, and the log and the chat
 * from where the bot left off.
 *
 * @param from         where the log starts: the sequence asked for, or 0 when an undo replaced entries before it
 * @param said         what the seats said since the last line the bot heard, or since the start with the log
 * @param lastLine     the last line heard with these
 * @param at           where the log ends, which the next look names
 * @param played       the journal's played size, which the bot's randomness takes
 * @param seed         the game's seed, or a number from its id
 * @param afterPeople  whether a person, or an empty seat, is asked with the bots before a skill check: what he says while
 *                     he thinks still counts for them
 */
public record BotView(String token, GameProjection game, LiveUpdateProjection log, int from, List<Said> said,
                      long lastLine, GamePoint at, int played, long seed, boolean afterPeople) {
}
