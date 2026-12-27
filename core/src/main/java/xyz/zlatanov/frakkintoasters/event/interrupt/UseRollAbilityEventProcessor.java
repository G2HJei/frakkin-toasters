package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;

import java.util.List;

public class UseRollAbilityEventProcessor extends EventProcessor<UseRollAbilityEvent> {

    @Override
    protected boolean isValid() {
        val window = game.turn().interruptWindow();
        if (window.isEmpty()) {
            return false;
        }
        if (event.ability() == null) {
            return event.card() == null && event.result() == null;
        }
        return (event.card() == null || holdsSkillCards(List.of(event.card())))
                && RollAbilities.isUse(game, player, used(), window.get());
    }

    @Override
    public Followup process() {
        if (event.ability() != null) {
            ops.interrupts().useAbility(used());
        }
        return Followup.NONE;
    }

    private UsedRollAbility used() {
        return new UsedRollAbility(event.playerNumber(), event.ability(), event.card(), event.result());
    }
}
