package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The current player picks which of the tied Cylons draws the new ally (rule 7.5.1).
public record ChooseAllyDrawerEvent(int playerNumber, int drawerNumber) implements PlayerEvent {
}
