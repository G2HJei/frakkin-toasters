package xyz.zlatanov.frakkintoasters.event.character;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FOR_LOVE;

// A player pays a cost in the Skill Cards he named, e.g. to move to another ship, in a game where another player has
// "For Love": she is asked first, unless forLoveAsked. It names no player, so it is the option to go on beside hers.
@Source(ability = FOR_LOVE)
public record PaidDiscardEvent(int discarderPlayerNumber, List<SkillCard> cards, boolean forLoveAsked) implements Event {
}
