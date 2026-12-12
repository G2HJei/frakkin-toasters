package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ShuffleNotACylonInEventProcessor extends EventProcessor<ShuffleNotACylonInEvent> {

    @Override
    public Followup process() {
        ops.loyaltyDeck().addNotACylon();
        return Followup.NONE;
    }
}
