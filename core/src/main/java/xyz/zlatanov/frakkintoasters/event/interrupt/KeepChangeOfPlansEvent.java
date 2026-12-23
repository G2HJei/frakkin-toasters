package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

// The pass of this "Change of Plans" is one Helena Cain's "Intolerant" may change too: its player leaves it in play, and the
// current player orders the two.
@Source(skillCard = SkillCardType.CHANGE_OF_PLANS)
public record KeepChangeOfPlansEvent(int playerNumber) implements PlayerEvent {
}
