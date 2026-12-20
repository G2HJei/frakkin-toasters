package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;

// Detention (New Caprica location) - skill check difficulty: 9, colors: POLITICS, TACTICS
// You may not move or add more than 2 cards to skill checks.
// Action: Pass this skill check to move to any New Caprica location.
public record DetentionEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return DETENTION;
    }
}
