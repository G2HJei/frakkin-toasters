package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;

import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ASSIGN_CHIEF_OF_STAFF;

// The Chief of Staff discards "Assign Chief of Staff", so the Politics Cards in the check count positive.
@Source(quorumCard = ASSIGN_CHIEF_OF_STAFF)
public record UseChiefOfStaffEvent(int playerNumber) implements PlayerEvent {
}
