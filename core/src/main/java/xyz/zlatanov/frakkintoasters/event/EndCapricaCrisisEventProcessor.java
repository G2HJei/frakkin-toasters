package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEventProcessor;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;

public class EndCapricaCrisisEventProcessor extends EventProcessor<EndCapricaCrisisEvent> {

    @Override
    protected boolean isValid() {
        return event.firstCard() >= 0;
    }

    // "When a crisis is played during a player's action step, resolve the prepare for jump after the other crisis effects"
    // (Zach Tewalthomas, 2016, in the BoardGameGeek FAQ). The card then leaves the turn, so no Activate Cylon Ships step of
    // it uses its ship icon: "Cylon ship icons ... never activate when the crisis is played from Caprica" (the same).
    @Override
    public Followup process() {
        val all = game.turn().crisisCards();
        val cards = all.subList(Math.min(event.firstCard(), all.size()), all.size());
        val icons = game.turn().endedEarly() || game.turn().prepareForJumpSkipped()
                ? new Event[0]
                : PrepareForJumpStepEventProcessor.icons(game, cards).toArray(Event[]::new);
        ops.discardCrisisCards(cards);
        return icons.length == 0 ? NONE : all(icons);
    }
}
