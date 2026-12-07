package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEventProcessor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.location.LocationActionProcessor;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;

public class CylonFleetEventProcessor extends LocationActionProcessor<CylonFleetEvent> {

    public static boolean canAct(GameView game) {
        return !game.turn().cylonShipsHeld();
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
            launch2RaidersAndHeavyRaider();
            return Followup.NONE;
        } else if (shipType == RAIDER) {
            return single(new ActivateRaidersEvent());
        } else if (shipType == HEAVY_RAIDER) {
            return single(new ActivateHeavyRaidersAndCenturionsEvent());
        } else {
            return single(new ActivateCylonBasestarsEvent());
        }
    }


    private void launch2RaidersAndHeavyRaider() {
        for (val basestar : galacticaBoard.shipsInSpace(BasestarView.class)) {
            if (!LaunchRaidersEventProcessor.canLaunch(basestar)) {
                continue;
            }
            ops.ship(basestar.id()).launchRaiders(2);
            ops.ship(basestar.id()).launchHeavyRaider();
        }
    }
}
