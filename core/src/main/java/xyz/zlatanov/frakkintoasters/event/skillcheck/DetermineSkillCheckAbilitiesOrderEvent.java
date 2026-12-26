package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;

// The cards are the ones at the reveal, kept for the journal's format: the processor reads the check, whose cards the
// abilities change.
public record DetermineSkillCheckAbilitiesOrderEvent(int playerNumber, List<SkillCard> cardsWithAbilities)
        implements PlayerEvent {

}
