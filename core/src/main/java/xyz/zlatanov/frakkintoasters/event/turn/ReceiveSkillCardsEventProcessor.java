package xyz.zlatanov.frakkintoasters.event.turn;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class ReceiveSkillCardsEventProcessor extends EventProcessor<ReceiveSkillCardsEvent> {

    @Override
    public Followup process() {
        return game.turn().endedEarly() ? NONE : ReceiveSkillsStepEventProcessor.draw(game, ops, game.currentPlayer());
    }
}
