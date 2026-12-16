package xyz.zlatanov.frakkintoasters.event.location.cylon;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.Launches;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;

public class CylonFleetEventProcessor extends LocationActionProcessor<CylonFleetEvent> {

    public static boolean canAct(GameView game) {
        return !game.cylonShipsHeld();
    }

    // "Cylon ships of one type" takes the basestars too, which attack Galactica: the designer's ruling (choices.md).
    @Override
    protected boolean isValidAction() {
        val shipType = event.typeToActivate();
        return shipType == null
                || shipType == RAIDER
                || shipType == HEAVY_RAIDER
                || shipType == BASESTAR;
    }

    @Override
    protected Followup act() {
        val shipType = event.typeToActivate();
        if (shipType == null) {
            // "Launch 2 raiders and 1 heavy raider from each basestar."
            return allOf(Launches.fromEachBasestar(game, ops, RAIDER, 2),
                    Launches.fromEachBasestar(game, ops, HEAVY_RAIDER, 1));
        } else if (shipType == RAIDER) {
            return single(new ActivateRaidersEvent());
        } else if (shipType == HEAVY_RAIDER) {
            return single(new ActivateHeavyRaidersAndCenturionsEvent());
        } else {
            return single(new ActivateCylonBasestarsEvent());
        }
    }
}
