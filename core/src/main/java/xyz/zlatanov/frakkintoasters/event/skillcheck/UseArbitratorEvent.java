package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;

import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ASSIGN_ARBITRATOR;

// The Arbitrator discards "Assign Arbitrator" to raise or lower the "Admiral's Quarters" difficulty by 3.
//
// @param adjustment 3 or -3
@Source(quorumCard = ASSIGN_ARBITRATOR)
public record UseArbitratorEvent(int playerNumber, int adjustment) implements PlayerEvent {
}
