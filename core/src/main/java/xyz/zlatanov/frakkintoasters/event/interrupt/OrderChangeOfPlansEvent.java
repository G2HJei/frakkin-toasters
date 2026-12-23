package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

// The current player orders the two changes of the same pass: the later one is what happens.
@Source(skillCard = SkillCardType.CHANGE_OF_PLANS)
public record OrderChangeOfPlansEvent(boolean beforeIntolerant) implements Event {
}
