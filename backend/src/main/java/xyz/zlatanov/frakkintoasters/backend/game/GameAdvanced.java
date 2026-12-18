package xyz.zlatanov.frakkintoasters.backend.game;

import java.util.List;
import java.util.UUID;

/**
 * A command changed a running game: an application event, published under the game's lock, so a listener only queues
 * what it does (the lock is reentrant, and a command from the listener would nest in it).
 *
 * @param asked   the players the game waits for
 * @param unasked the players who may act unasked: a Cylon Leader holding Motive Cards
 * @param ahead   the players who aren't asked yet and may choose their cards into the skill check under way: not who has
 *                no card to put in, chose them already, or passes the check once
 */
public record GameAdvanced(UUID gameBundleId, int sequence, List<Integer> asked, List<Integer> unasked,
                           List<Integer> ahead) {
}
