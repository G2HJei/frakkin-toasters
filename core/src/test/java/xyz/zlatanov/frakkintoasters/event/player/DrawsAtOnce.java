package xyz.zlatanov.frakkintoasters.event.player;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_1;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_3;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.MAY_DRAW_2;

/**
 * What {@link SimultaneousDraws} queues for several players.
 */
@NoArgsConstructor(access = PRIVATE)
public final class DrawsAtOnce {

    public static PlayerDecisionEvent<PickDrawEvent> pick(int player, EventConstraint count) {
        return new PlayerDecisionEvent<>(player, PickDrawEvent.class, count);
    }

    @SafeVarargs
    public static Followup drawAtOnce(PlayerDecisionEvent<PickDrawEvent>... picks) {
        return all(Stream.of(Arrays.stream(picks).map(DrawsAtOnce::owed),
                        Stream.of(new SimultaneousDecisionsEvent(List.of(picks)), new DrawPickedCardsEvent()))
                .flatMap(events -> events)
                .toArray(Event[]::new));
    }

    private static Event owed(PlayerDecisionEvent<PickDrawEvent> pick) {
        EventConstraint limit = pick.eventConstraints().getFirst();
        int count = limit == DRAW_EXACTLY_1 ? 1 : limit == DRAW_EXACTLY_3 ? 3 : 2;
        return new OweDrawEvent(pick.playerNumber(), count, limit == MAY_DRAW_2);
    }
}
