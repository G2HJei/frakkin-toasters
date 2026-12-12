package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.Objects;

public class PlaceTraumaOnAllyEventProcessor extends EventProcessor<PlaceTraumaOnAllyEvent> {

    @Override
    protected boolean isValid() {
        return event.card() != null && event.token() != null && player.trauma().contains(event.token())
                && game.allies().ally(event.card())
                .filter(ally -> ally.token() == null && Objects.equals(ally.drawnBy(), player.number()))
                .isPresent();
    }

    @Override
    public Followup process() {
        ops.trauma().placeOnAlly(player.number(), event.card(), event.token());
        return Followup.NONE;
    }
}
