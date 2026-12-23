package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The player has to discard that many Skill Cards of his choice, which he picks once it is known how many everyone
// discards (SimultaneousDiscards).
public record OweDiscardEvent(int playerNumber, int count) implements PlayerEvent {
}
