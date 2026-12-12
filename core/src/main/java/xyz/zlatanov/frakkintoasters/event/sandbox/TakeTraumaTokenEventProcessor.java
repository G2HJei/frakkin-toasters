package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import java.util.List;

public class TakeTraumaTokenEventProcessor extends EventProcessor<TakeTraumaTokenEvent> {

    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && event.token() != null
                && game.player(event.targetPlayerNumber()).trauma().contains(event.token());
    }

    @Override
    public Followup process() {
        ops.trauma().discard(event.targetPlayerNumber(), List.of(event.token()));
        return Followup.NONE;
    }
}
