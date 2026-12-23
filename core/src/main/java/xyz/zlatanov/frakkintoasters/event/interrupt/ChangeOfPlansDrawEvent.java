package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

// "Change of Plans": "Instead of resolving the "pass" result, each human player draws 2 Skill Cards."
@Source(skillCard = SkillCardType.CHANGE_OF_PLANS)
public record ChangeOfPlansDrawEvent() implements Event {
}
