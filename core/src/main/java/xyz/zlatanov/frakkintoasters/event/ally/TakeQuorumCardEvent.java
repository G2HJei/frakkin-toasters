package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;

import java.util.List;

/**
 * Aaron Doral's upper result, decided: the card the player keeps and plays at once, and the others at the bottom of the
 * Quorum deck, the first of them highest.
 *
 * @param card null when he could play none of them
 */
public record TakeQuorumCardEvent(int playerNumber, QuorumCard card, List<QuorumCard> bottom) implements PlayerEvent {

    public TakeQuorumCardEvent {
        bottom = bottom == null ? null : List.copyOf(bottom);
    }
}
