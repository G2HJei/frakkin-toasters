package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// A damaged location loses its allies, which are replaced (rule 11.7.2.3).
public record RemoveAlliesEvent(Location location) implements Event {
}
