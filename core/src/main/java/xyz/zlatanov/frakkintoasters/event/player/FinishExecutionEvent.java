package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;

// Ends the execution of a human character once his player has chosen a new one: the player gets a new Loyalty Card, and
// the titles the executed character held change hands (rules 7.1, 7.3).
// onNewCaprica: the character was executed there, which sends a new Boomer to "Detention" (rule A2.1.1.15).
public record FinishExecutionEvent(int playerNumber, Character executedCharacter, boolean onNewCaprica) implements PlayerEvent {

    public FinishExecutionEvent(int playerNumber, Character executedCharacter) {
        this(playerNumber, executedCharacter, false);
    }
}
