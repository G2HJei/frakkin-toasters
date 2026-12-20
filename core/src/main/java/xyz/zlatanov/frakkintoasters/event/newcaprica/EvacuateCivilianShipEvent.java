package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;

// Evacuates the top Prepared ship to a viper launch area, once Galactica is back in orbit (rule 14.5.2).
public record EvacuateCivilianShipEvent(int playerNumber, Location area) implements PlayerEvent {
}
