package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class ReorderTopCrisisCardsEventProcessor extends EventProcessor<ReorderTopCrisisCardsEvent> {

    @Override
    protected boolean isValid() {
        if (event.order() == null || event.order().stream().anyMatch(Objects::isNull)) {
            return false;
        }
        val top = new ArrayList<>(HybridTankEventProcessor.top(game));
        val order = new ArrayList<>(event.order());
        top.sort(Comparator.comparing(CrisisCard::ordinal));
        order.sort(Comparator.comparing(CrisisCard::ordinal));
        return top.equals(order);
    }

    @Override
    public Followup process() {
        ops.reorderTopCrisisCards(event.order());
        return NONE;
    }
}
