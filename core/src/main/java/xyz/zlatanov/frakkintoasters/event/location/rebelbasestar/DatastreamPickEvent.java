package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.event.constraint.ConstrainedEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.board.Location.DATASTREAM;

// The cards "Datastream" takes. The decision's constraint names the deck (EventConstraint.pickedColor).
@Source(location = DATASTREAM)
public record DatastreamPickEvent(int playerNumber, List<SkillCard> cards, EventConstraint deck)
        implements PlayerEvent, ConstrainedEvent {

    public DatastreamPickEvent(int playerNumber, List<SkillCard> cards) {
        this(playerNumber, cards, null);
    }

    @Override
    public DatastreamPickEvent withConstraints(List<EventConstraint> constraints) {
        return new DatastreamPickEvent(playerNumber, cards, ConstrainedEvent.atMostOne(constraints));
    }
}
