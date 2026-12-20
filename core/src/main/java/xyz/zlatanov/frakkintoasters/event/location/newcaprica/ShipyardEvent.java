package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.SHIPYARD;

// Shipyard (New Caprica location)
// Human Action: Prepare or evacuate 1 civilian ship. After an evacuation, you may move to any Galactica location.
// launchArea: the viper launch area the evacuated ship goes to, null to prepare one.
public record ShipyardEvent(int playerNumber, Location launchArea) implements LocationEvent {

    @Override
    public Location location() {
        return SHIPYARD;
    }
}
