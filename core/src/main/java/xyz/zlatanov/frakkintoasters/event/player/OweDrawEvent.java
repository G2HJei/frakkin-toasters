package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The player draws that many Skill Cards of the colors he picks, or may draw them, at the same time as others do
// (SimultaneousDraws).
public record OweDrawEvent(int playerNumber, int count, boolean optional) implements PlayerEvent {
}
