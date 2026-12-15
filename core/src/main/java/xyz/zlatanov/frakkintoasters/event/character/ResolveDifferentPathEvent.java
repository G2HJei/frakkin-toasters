package xyz.zlatanov.frakkintoasters.event.character;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.CHOOSE_A_DIFFERENT_PATH;

// "Choose a Different Path"'s result resolves, when "Moral Compass" could have changed it to a section and didn't.
@Source(ability = CHOOSE_A_DIFFERENT_PATH)
public record ResolveDifferentPathEvent(CrisisCard card) implements Event {
}
