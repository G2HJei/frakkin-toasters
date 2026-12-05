package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.HUB_DESTROYED;

// Hub Destroyed (the Cylon Locations overlay's destroyed side, Daybreak): no Skill Cards in the Receive Skills step, and
// the Super Crisis Cards are discarded then. Action: discard 3 Skill Cards, draw a Super Crisis Card and move to the
// "Cylon Fleet" (HubDestroyedDrawEvent, after the discard).
public record HubDestroyedEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return HUB_DESTROYED;
    }
}
