package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;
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
        }
        return ask(game, ops, window);
    }

    static Followup ask(GameView game, GameOps ops, InterruptWindow window) {
        val decisions = decisions(game, window);
        if (decisions.isEmpty()) {
            return NONE; // no pause, so a pause shows only that someone holds a card or an ability
        }
        ops.interrupts().openWindow(window);
        // Every holder is asked at once; the close settles what they played between them (rule 13.3).
        return all(simultaneous(decisions), single(new CloseInterruptWindowEvent()));
    }

    // a player's cards, then his ability
    private static List<PlayerDecisionEvent<?>> decisions(GameView game, InterruptWindow window) {
        if ((window.startsDieRoll() || window.followsDieRoll()) && game.turn().dieRoll().fixed()) {
            return List.of(); // "Longshot", "Hotshot": nothing modifies or rerolls the face (rule A2.1.1.13)
        }
        return playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .flatMap(player -> Stream.of(
                                holdsCardFor(game, player, window) ? PlayInterruptCardEvent.class : null,
                                hasAbilityFor(game, player, window) ? UseRollAbilityEvent.class : null)
                        .filter(Objects::nonNull)
                        .<PlayerDecisionEvent<?>>map(answer -> new PlayerDecisionEvent<>(player.number(), answer)))
                .toList();
    }
}
