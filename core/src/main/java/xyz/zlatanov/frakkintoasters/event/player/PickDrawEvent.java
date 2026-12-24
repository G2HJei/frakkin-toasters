package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.ConstrainedEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.List;
import java.util.Map;

// The colors of the Skill Cards the player draws at the same time as others do, which everyone sees. He gets them at once,
// or once everyone picked where a deck may run out (DrawPickedCardsEvent). An empty selection draws nothing, where he may.
public record PickDrawEvent(int playerNumber, Map<SkillCardColor, Integer> selection,
                            EventConstraint drawLimit) implements PlayerEvent, ConstrainedEvent {

    @Override
    public PickDrawEvent withConstraints(List<EventConstraint> constraints) {
        return new PickDrawEvent(playerNumber, selection, ConstrainedEvent.atMostOne(constraints));
    }
}
