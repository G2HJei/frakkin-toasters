package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;

// Occupation Authority (New Caprica location)
// Cylon Action: Activate 1 occupation force, then place 1 here. The activation moves every one of them (rule 8.6.1.2).
public record OccupationAuthorityCylonEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return OCCUPATION_AUTHORITY;
    }
}
