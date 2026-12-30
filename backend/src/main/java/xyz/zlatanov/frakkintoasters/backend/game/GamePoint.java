package xyz.zlatanov.frakkintoasters.backend.game;

/**
 * Where a running game stands, as the server knows it: the sequence would tell a player how many entries of the journal
 * he isn't shown ({@link StateTokens}).
 *
 * @param sequence the journal's size
 * @param epoch    {@link GameSession#epoch()}
 */
public record GamePoint(int sequence, long epoch) {
}
