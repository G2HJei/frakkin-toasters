package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// "Scanned": he removes raiders from the main board one at a time, each from an area of his choice.
//
// @param count the raiders he still removes, this one included
public record ScanRaidersEvent(int playerNumber, Location area, int count) implements PlayerEvent {
}
