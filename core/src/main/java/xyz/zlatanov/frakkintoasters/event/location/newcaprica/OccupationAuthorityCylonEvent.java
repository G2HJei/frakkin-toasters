package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;

// Occupation Authority (New Caprica location)
// Cylon Action: Activate 1 occupation force, then place 1 here. "The board overrides the rulebook here, and only 1 force
// is activated" (Corey Konieczka in the BoardGameGeek FAQ).
public record OccupationAuthorityCylonEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return OCCUPATION_AUTHORITY;
    }
}
