package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import static xyz.zlatanov.frakkintoasters.state.board.Location.DATASTREAM;

// "Datastream": for its cost (RebelBasestarCost), the player takes any 3 cards of one Skill deck, from its draw pile and
// its discard pile (DatastreamPickEvent), then that discard pile is shuffled into the deck. Treachery is a deck too.
public record DatastreamEvent(int playerNumber, SuperCrisisCard superCrisisCard, SkillCardColor color)
        implements LocationEvent {

    @Override
    public Location location() {
        return DATASTREAM;
    }
}
