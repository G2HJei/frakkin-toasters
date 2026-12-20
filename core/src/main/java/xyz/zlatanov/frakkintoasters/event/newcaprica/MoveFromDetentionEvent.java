package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// He passed "Detention"'s check: he moves to any location on New Caprica (rule A2.2.6.1), but the "Medical Center", as
// nobody moves to a hazardous location by his own choice (rule 8.3.1).
public record MoveFromDetentionEvent(int playerNumber, Location destination) implements PlayerEvent {
}
