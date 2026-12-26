package xyz.zlatanov.frakkintoasters.event.skillcheck.ability;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.QUICK_THINKING;

public class QuickThinkingEventProcessor extends EventProcessor<QuickThinkingEvent> {

    private static final int MAX_STRENGTH = 3;

    // A card to take, or none to decline.
    @Override
    protected boolean isValid() {
        val card = event.cardToRemove();
        if (card == null) {
            return true;
        }
        return game.activeSkillCheck().dividedCards().contains(card) && canTake(card);
    }

    // "Quick thinking looks at the printed value of the card", not one "Establish Network" doubled (Tim Uren in the
    // BoardGameGeek FAQ).
    public static boolean canTake(SkillCard card) {
        return card.type() != QUICK_THINKING && card.value() <= MAX_STRENGTH;
    }

    @Override
    public Followup process() {
        if (event.cardToRemove() != null) {
            ops.skillCheck().giveCardToPlayer(event.cardToRemove(), game.turn().currentPlayerNumber());
        }
        return Followup.NONE;
    }
}
