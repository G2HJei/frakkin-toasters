package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// "Occupation Authority": "Activate 1 occupation force", a token its player picks by where it stands.
@Source(location = Location.OCCUPATION_AUTHORITY)
public record ActivateOccupationForceEvent(int playerNumber, Location location) implements PlayerEvent {
}
