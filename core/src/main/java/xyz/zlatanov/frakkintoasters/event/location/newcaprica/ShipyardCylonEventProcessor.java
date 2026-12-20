package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PlaceLockedShipEvent;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.location.newcaprica.ActionSide.takesCylonAction;

public class ShipyardCylonEventProcessor extends LocationActionProcessor<ShipyardCylonEvent> {

    public static boolean canAct(GameView game) {
        return !game.boards().newCaprica().lockedShips().isEmpty();
    }

    @Override
    protected boolean isValidAction() {
        return takesCylonAction(game, player) && canAct(game);
    }

    @Override
    protected Followup act() {
        val ship = ops.newCaprica().lookAtTopLockedShip(player.number());
        return one(new PlaceLockedShipEvent(player.number(), ship, null), new PlaceLockedShipEvent(player.number(), null, ship));
    }
}
