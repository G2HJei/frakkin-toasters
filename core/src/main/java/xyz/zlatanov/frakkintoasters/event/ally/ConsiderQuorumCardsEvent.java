package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Aaron Doral's upper result: the player looks at the top 3 Quorum Cards and keeps one he can play (choices.md).
public record ConsiderQuorumCardsEvent(int playerNumber) implements PlayerEvent {
}
