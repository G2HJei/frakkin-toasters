package xyz.zlatanov.frakkintoasters.event.trauma;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// A player who starts his turn in "Sickbay" or the "Brig" takes the trauma token there (rules 8.2.1, 9.2.2, 9.3.1).
public record TakeLocationTraumaEvent(int playerNumber, Location location) implements PlayerEvent {
}
