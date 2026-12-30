package xyz.zlatanov.frakkintoasters.bot.talk;

import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.Situation;

import java.util.Optional;

/**
 * What a bot has to say about one matter, from what its seat knows and has heard: its own lines are among those, so it
 * says nothing twice.
 */
public interface Talker {

    Optional<Line> say(Situation situation, Cue cue);

    /**
     * What it says of its move, right before it makes it.
     */
    default Optional<Line> say(Situation situation, BotMove move) {
        return Optional.empty();
    }
}
