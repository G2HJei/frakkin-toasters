package xyz.zlatanov.frakkintoasters.engine;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class QueuingSecretTestEventProcessor extends EventProcessor<QueuingSecretTestEvent> {

    @Override
    public Followup process() {
        return single(new NoOpEvent(player.number()));
    }
}
