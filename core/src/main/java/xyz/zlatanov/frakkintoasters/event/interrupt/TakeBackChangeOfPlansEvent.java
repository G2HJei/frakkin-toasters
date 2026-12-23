package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.Source;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

// "Before the current player chooses the order, the player who wishes to play "Change of Plans" has the opportunity to
// return the card to his hand instead." (Tim Uren in the BoardGameGeek FAQ, of "Intolerant")
@Source(skillCard = SkillCardType.CHANGE_OF_PLANS)
public record TakeBackChangeOfPlansEvent(int playerNumber) implements PlayerEvent {
}
