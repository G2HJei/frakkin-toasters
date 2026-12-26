package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;

import java.util.Objects;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.simultaneous;
import static xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor.holdsCardFor;
import static xyz.zlatanov.frakkintoasters.event.interrupt.RollAbilities.hasAbilityFor;

public class OpenInterruptWindowEventProcessor extends EventProcessor<OpenInterruptWindowEvent> {

    @Override
    protected boolean isValid() {
        return event.window() != null && game.turn().interruptWindow().isEmpty();
    }

    @Override
    public Followup process() {
        val window = event.window();
        if (window.startsDieRoll()) {
            ops.startDieRoll(window.rollFor(), window.roller());
        } else if (window.followsDieRoll() && game.turn().dieRoll().fixed()) {
            return NONE; // "Longshot", "Hotshot": nothing modifies or rerolls the face (rule A2.1.1.13)
        }
        val abilitiesNext = !game.options().waitForInterrupts() && (window.startsDieRoll() || window.followsDieRoll());
        val decisions = playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .flatMap(player -> Stream.of(
                                holdsCardFor(game, player, window) ? PlayInterruptCardEvent.class : null,
                                !abilitiesNext && hasAbilityFor(game, player, window) ? UseRollAbilityEvent.class : null)
                        .filter(Objects::nonNull)
                        .<PlayerDecisionEvent<?>>map(answer -> new PlayerDecisionEvent<>(player.number(), answer)))
                .toList();
        if (decisions.isEmpty()) {
            // no pause, so a pause shows only that someone holds a card or an ability
            return abilitiesNext ? RollAbilities.askAfterCards(game, window) : NONE;
        }
        ops.interrupts().openWindow(window);
        // Every holder answers at once; the close settles what they played between them (rule 13.3).
        return all(simultaneous(decisions), single(new CloseInterruptWindowEvent(abilitiesNext)));
    }
}
