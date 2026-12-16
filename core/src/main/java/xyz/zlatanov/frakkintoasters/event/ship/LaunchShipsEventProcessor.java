package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.HEAVY_RAIDER;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;

public class LaunchShipsEventProcessor extends EventProcessor<LaunchShipsEvent> {

    @Override
    protected boolean isValid() {
        return (event.shipType() == RAIDER || event.shipType() == HEAVY_RAIDER)
                && event.count() > 0 && event.count() <= Launches.left(game, event.shipType())
                && galacticaBoard.shipsInSpace(BasestarView.class).stream()
                .anyMatch(basestar -> basestar.id() == event.basestarId() && Launches.canLaunch(basestar));
    }

    @Override
    public Followup process() {
        Launches.launch(ops, event.basestarId(), event.shipType(), event.count());
        return NONE;
    }
}
