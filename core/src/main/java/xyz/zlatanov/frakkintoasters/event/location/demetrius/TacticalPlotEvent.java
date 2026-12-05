package xyz.zlatanov.frakkintoasters.event.location.demetrius;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.TACTICAL_PLOT;

// "Tactical Plot": the player looks at the top Mission Card and puts it back on top or at the bottom.
public record TacticalPlotEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return TACTICAL_PLOT;
    }
}
