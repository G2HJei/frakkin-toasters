package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.ship.CylonShip;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import java.util.List;

public interface CylonShipsView {

    int available(ShipType shipType);

    int availableCenturions();

    // the basestars, raiders and heavy raiders in the supply, by id
    List<CylonShip> ships();
}
