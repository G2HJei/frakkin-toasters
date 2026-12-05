package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;

// The Rebel Basestar comes into play with its allegiance marker on that side, or the marker turns to it (rule 9.10.1):
// "Cylon Civil War"'s pass and fail. Whoever is on the board stays (choices.md).
public record PlaceRebelBasestarEvent(Allegiance allegiance) implements Event {
}
