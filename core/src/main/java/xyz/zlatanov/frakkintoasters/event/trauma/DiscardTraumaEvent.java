package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.ConstrainedEvent;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;

// The player discards trauma tokens of his choice, face down into the pool (rule 4.5.2). A DISCARD_EXACTLY_n constraint
// says how many: all of his when he holds fewer.
public record DiscardTraumaEvent(int playerNumber, List<TraumaToken> tokens,
                                 EventConstraint discardLimit) implements PlayerEvent, ConstrainedEvent {

    public DiscardTraumaEvent(int playerNumber, List<TraumaToken> tokens) {
        this(playerNumber, tokens, null);
    }

    @Override
    public DiscardTraumaEvent withConstraints(List<EventConstraint> constraints) {
        return new DiscardTraumaEvent(playerNumber, tokens, ConstrainedEvent.atMostOne(constraints));
    }
}
