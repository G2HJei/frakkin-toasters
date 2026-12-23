package xyz.zlatanov.frakkintoasters.event.character;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.RELUCTANT;

// Louis Hoshi pays for the card he plays ("Reluctant") in a game where another player has "For Love": she is asked first,
// unless forLoveAsked. It names no player, so it is the option to go on beside hers.
@Source(ability = RELUCTANT)
public record ReluctantDiscardEvent(int discarderPlayerNumber, SkillCard played, boolean forLoveAsked) implements Event {
}
