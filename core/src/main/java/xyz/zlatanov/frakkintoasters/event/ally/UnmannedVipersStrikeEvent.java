package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// Lee "Apollo" Adama's upper result: each unmanned viper destroys a raider in its area.
public record UnmannedVipersStrikeEvent(int playerNumber) implements PlayerEvent {
}
