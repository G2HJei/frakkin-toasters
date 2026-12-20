package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class DestroyStackedShipEventProcessor extends EventProcessor<DestroyStackedShipEvent> {

    @Override
    public Followup process() {
        game.boards().newCaprica().nextShipLost().ifPresent(ship -> ops.ship(ship.id()).destroyFromStack());
        return Followup.NONE;
    }
}
