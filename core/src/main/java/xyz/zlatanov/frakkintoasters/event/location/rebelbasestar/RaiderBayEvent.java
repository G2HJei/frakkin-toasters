package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;

import static xyz.zlatanov.frakkintoasters.state.board.Location.RAIDER_BAY;

// "Raider Bay": for its cost (RebelBasestarCost), the player places 2 raiders or 4 unmanned vipers (shipType RAIDER or
// VIPER) in a space area and activates exactly those (rule 9.10.2).
public record RaiderBayEvent(int playerNumber, SuperCrisisCard superCrisisCard, Location area, ShipType shipType)
        implements LocationEvent {

    @Override
    public Location location() {
        return RAIDER_BAY;
    }
}
