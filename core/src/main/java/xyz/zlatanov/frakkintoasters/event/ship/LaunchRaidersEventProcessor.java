package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.BASESTAR;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.RAIDER;

public class LaunchRaidersEventProcessor extends EventProcessor<LaunchRaidersEvent> {

    @Override
    public Followup process() {
        if (game.cylonShipsHeld()) {
            return NONE; // "Negotiation": no Cylon ship launches or activates for the rest of the turn
        }
        if (galacticaBoard.shipsInSpace(BasestarView.class).isEmpty()) {
            return event.icon() ? placeBasestarOnCylonFleetBoard() : NONE;
        }
        return Launches.fromEachBasestar(game, ops, RAIDER, event.raidersPerBasestar());
    }

    private Followup placeBasestarOnCylonFleetBoard() {
        return all(
                new PlaceShipOnCylonFleetBoardEvent(BASESTAR),
                new AdvancePursuitTrackEvent());
    }
}
