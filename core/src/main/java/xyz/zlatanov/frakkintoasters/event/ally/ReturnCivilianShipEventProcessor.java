package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ReturnCivilianShipEventProcessor extends EventProcessor<ReturnCivilianShipEvent> {

    @Override
    protected boolean isValid() {
        return ArrangeCivilianShipsEventProcessor.civilianShips(game).stream().anyMatch(ship -> ship.id() == event.shipId());
    }

    // As an escorted ship goes back (rule 9.10): whoever knew it forgets it, and the pile is shuffled.
    @Override
    public Followup process() {
        ops.ship(event.shipId()).escort();
        return Followup.NONE;
    }
}
