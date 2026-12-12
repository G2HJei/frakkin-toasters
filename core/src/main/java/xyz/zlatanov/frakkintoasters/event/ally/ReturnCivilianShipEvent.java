package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Louis Hoshi's upper result: a civilian ship in space goes back into the pile, which is shuffled.
public record ReturnCivilianShipEvent(int playerNumber, int shipId) implements PlayerEvent {
}
