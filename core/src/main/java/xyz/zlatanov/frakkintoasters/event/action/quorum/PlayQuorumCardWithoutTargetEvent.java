package xyz.zlatanov.frakkintoasters.event.action.quorum;

import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;

/**
 * Plays a Quorum Card that has nobody and nothing to act on, e.g. "Execute Prisoner" with an empty "Brig". The one play
 * whose record isn't its card.
 */
public record PlayQuorumCardWithoutTargetEvent(int playerNumber, QuorumCard card) implements QuorumCardEvent {
}
