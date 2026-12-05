package xyz.zlatanov.frakkintoasters.event.location.demetrius;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIDGE;

// "Bridge": the top Mission Card goes on "Active Mission" and its check is made; the current player draws no Crisis
// Card this turn (rules 9.9.1, 9.9.2).
public record BridgeEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return BRIDGE;
    }
}
