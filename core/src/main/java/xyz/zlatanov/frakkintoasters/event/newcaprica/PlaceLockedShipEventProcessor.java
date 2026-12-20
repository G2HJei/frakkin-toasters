package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class PlaceLockedShipEventProcessor extends EventProcessor<PlaceLockedShipEvent> {

    @Override
    protected boolean isValid() {
        val locked = game.boards().newCaprica().lockedShips();
        val placed = event.top() != null ? event.top() : event.bottom();
        return (event.top() == null) != (event.bottom() == null)
                && !locked.isEmpty() && locked.getFirst().equals(placed);
    }

    @Override
    public Followup process() {
        ops.newCaprica().putBackTopLockedShip(player.number(), event.top() != null);
        return Followup.NONE;
    }
}
