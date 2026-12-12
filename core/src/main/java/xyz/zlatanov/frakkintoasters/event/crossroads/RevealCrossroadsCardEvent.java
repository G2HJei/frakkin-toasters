package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// His card and his token face up, and the matching result (rule 15.3.4), clockwise from the current player.
public record RevealCrossroadsCardEvent(int playerNumber) implements PlayerEvent {
}
