package xyz.zlatanov.frakkintoasters.state.ally;

import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

/**
 * An ally token on the board, with the trauma token on it.
 *
 * @param drawnBy  the player who drew it, who puts his token on it; null at setup and for a sandbox's
 * @param token    null until a token is put on it, or when none was left in the pool
 * @param placedBy the player whose token it is, null for a pool token: only he knows it (choices.md)
 */
public record AllyInPlay(AllyCard card, Integer drawnBy, TraumaToken token, Integer placedBy) {

    public Location location() {
        return card.location();
    }
}
