package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Prepares the top Locked ship: it goes under the Prepared ones (rule 14.3.1).
public record PrepareCivilianShipEvent(int playerNumber) implements PlayerEvent {
}
