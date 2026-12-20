package xyz.zlatanov.frakkintoasters.event.location.newcaprica;

import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import static xyz.zlatanov.frakkintoasters.state.board.Location.OCCUPATION_AUTHORITY;

// Occupation Authority (New Caprica location)
// Human Action: If you are the President, draw 1 Quorum Card. You may then play 1 from your hand.
public record OccupationAuthorityEvent(int playerNumber) implements LocationEvent {

    @Override
    public Location location() {
        return OCCUPATION_AUTHORITY;
    }
}
