package xyz.zlatanov.frakkintoasters.event.action.character;

import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEvent;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.COUP;

// Felix Gaeta's "Coup", once per game: he becomes Admiral, moving from the "Brig" to "Command" first if he is there, or
// from "Detention" to "Resistance HQ" while Galactica is away and to "Command" after its return (A2.1.1.5).
@Source(ability = COUP)
public record CoupEvent(int playerNumber) implements CharacterActionEvent {
}
