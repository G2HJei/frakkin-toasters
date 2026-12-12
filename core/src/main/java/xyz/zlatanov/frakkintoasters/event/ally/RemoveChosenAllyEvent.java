package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// A new character's ally leaves the board and is replaced (rule 7.5).
public record RemoveChosenAllyEvent(int playerNumber) implements PlayerEvent {
}
