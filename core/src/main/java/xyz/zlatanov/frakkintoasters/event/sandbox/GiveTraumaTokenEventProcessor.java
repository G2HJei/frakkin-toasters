package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor;

import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

public class GiveTraumaTokenEventProcessor extends EventProcessor<GiveTraumaTokenEvent> {

    // A player holds no disaster: it resolves as it is drawn.
    @Override
    protected boolean isValid() {
        return isPlayer(event.targetPlayerNumber()) && event.token() != null && event.token() != DISASTER
                && DrawTraumaEventProcessor.hasTrauma(game, event.targetPlayerNumber())
                && game.trauma().pool().get(event.token()) > 0;
    }

    @Override
    public Followup process() {
        ops.sandbox().giveTraumaToken(event.targetPlayerNumber(), event.token());
        return Followup.NONE;
    }
}
