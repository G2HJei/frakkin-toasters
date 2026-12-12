package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// "Miraculous Return"'s lower result: a basestar of his choice on the main board is damaged.
public record DamageChosenBasestarEvent(int playerNumber, int basestarId) implements PlayerEvent {
}
