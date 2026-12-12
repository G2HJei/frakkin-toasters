package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;

// The President picks which of the tied humans the Trial eliminates (rule 15.4.1 step 5).
public record ChooseTrialEliminationEvent(int playerNumber, int eliminatedPlayerNumber) implements PlayerEvent {
}
