package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.simultaneous;

public class OpenRollAbilityWindowEventProcessor extends EventProcessor<OpenRollAbilityWindowEvent> {

    @Override
    protected boolean isValid() {
        return event.window() != null && game.turn().interruptWindow().isEmpty();
    }

    @Override
    public Followup process() {
        val decisions = playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(player -> RollAbilities.canUseAny(game, player, event.window()))
                .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player.number(), UseRollAbilityEvent.class))
                .toList();
        if (decisions.isEmpty()) {
            return NONE;
        }
        ops.interrupts().openWindow(event.window());
        return all(simultaneous(decisions), single(new CloseInterruptWindowEvent()));
    }
}
