package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

import java.util.List;

// Chief Galen Tyrol's upper result, with the locations: up to 2 damaged Galactica locations repaired.
public record RepairLocationsEvent(int playerNumber, List<Location> locations) implements PlayerEvent {

    public RepairLocationsEvent {
        locations = locations == null ? null : List.copyOf(locations);
    }
}
