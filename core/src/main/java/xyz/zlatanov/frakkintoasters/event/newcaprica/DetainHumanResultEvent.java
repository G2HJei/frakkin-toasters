package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// After the die roll of a Cylon player who detains a human.
public record DetainHumanResultEvent(int playerNumber, int targetPlayerNumber) implements PlayerEvent {
}
