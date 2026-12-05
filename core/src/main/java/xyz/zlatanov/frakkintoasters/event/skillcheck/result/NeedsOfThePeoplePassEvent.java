package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// "Needs of the People" passed: besides the food, the current player picks a damaged location to repair.
public record NeedsOfThePeoplePassEvent(int playerNumber, Location location) implements PlayerEvent {
}
