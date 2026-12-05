package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;

import java.util.Objects;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class DatastreamPickEventProcessor extends EventProcessor<DatastreamPickEvent> {

    @Override
    protected boolean isValid() {
        if (event.deck() == null || event.cards() == null || event.cards().stream().anyMatch(Objects::isNull)) {
            return false;
        }
        val color = event.deck().pickedColor();
        if (color == null) {
            throw new FrakCallTheAdmiralException("A pick doesn't take " + event.deck());
        }
        // each card takes one copy, as the deck holds equal cards
        val cards = DatastreamEventProcessor.cards(game, color);
        return event.cards().size() == DatastreamEventProcessor.toTake(game, color)
                && event.cards().stream().allMatch(cards::remove);
    }

    @Override
    public Followup process() {
        ops.player(player.number()).takeFromSkillDeck(event.deck().pickedColor(), event.cards());
        return NONE;
    }
}
