package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

/**
 * The player draws the next ally that fits and puts a trauma token on it (rules 7.5.1, 8.3.6.1).
 *
 * @param ownToken one of his own tokens, of his choice; a pool token unseen when false, when he holds none or when he
 *                 has no character
 */
public record DrawAllyEvent(int playerNumber, boolean ownToken) implements PlayerEvent {
}
