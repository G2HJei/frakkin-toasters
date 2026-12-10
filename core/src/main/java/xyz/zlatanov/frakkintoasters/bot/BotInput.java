package xyz.zlatanov.frakkintoasters.bot;

import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;

import java.util.Random;

/**
 * What a bot's seat knows, and nothing more (agents/bots.md, decision 2).
 *
 * @param projection the game for the seat's viewer, with the answers it is asked for
 * @param memory     what the seat's log told it so far, folded up to the projection's journal
 * @param random     the bot's own, never the game's ({@link Bot#random})
 */
public record BotInput(GameProjection projection, BotMemory memory, BotTuning tuning, Random random) {

    public int seat() {
        if (!(projection.viewer() instanceof Viewer.PlayerViewer(int seat))) {
            throw new IllegalArgumentException("A bot holds a seat, not " + projection.viewer());
        }
        return seat;
    }
}
