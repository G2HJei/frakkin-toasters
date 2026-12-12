package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;

public class RepairDamagedVipersEventProcessor extends EventProcessor<RepairDamagedVipersEvent> {

    @Override
    protected boolean isValid() {
        return event.count() > 0 && !game.boards().galactica().damagedShips().isEmpty();
    }

    @Override
    public Followup process() {
        game.boards().galactica().damagedShips().stream()
                .map(Ship::id)
                .sorted()
                .limit(event.count())
                .toList()
                .forEach(id -> ops.ship(id).repair());
        return Followup.NONE;
    }
}
