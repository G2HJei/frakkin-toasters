package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.interrupt.RollAbilities.rerolls;

public class FirstRerollEventProcessor extends EventProcessor<FirstRerollEvent> {

    public static List<UsedRollAbility> rerollsInWindow(GameView game) {
        return game.turn().windowAbilities().stream()
                .filter(used -> rerolls(used.ability()))
                .toList();
    }

    @Override
    protected boolean isValid() {
        val rerolls = rerollsInWindow(game);
        return game.turn().interruptWindow().isPresent()
                && rerolls.size() > 1
                && rerolls.stream().anyMatch(used -> used.ability() == event.ability());
    }

    // The other reroll leaves the window, which opens again on the new roll, where it can still be used.
    @Override
    public Followup process() {
        rerollsInWindow(game).stream()
                .filter(used -> used.ability() != event.ability())
                .forEach(used -> ops.interrupts().withdraw(used));
        return NONE;
    }
}
