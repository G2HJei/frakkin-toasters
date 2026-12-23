package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.ConstrainedEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

// The Skill Cards the player discards at the same time as others do. They stay in his hand, and secret, until everyone
// picked: DiscardPickedCardsEvent.
public record PickDiscardEvent(int playerNumber, List<SkillCard> cards,
                               EventConstraint discardLimit) implements PlayerEvent, SecretEvent, ConstrainedEvent {

    @Override
    public PickDiscardEvent withConstraints(List<EventConstraint> constraints) {
        return new PickDiscardEvent(playerNumber, cards, ConstrainedEvent.atMostOne(constraints));
    }
}
