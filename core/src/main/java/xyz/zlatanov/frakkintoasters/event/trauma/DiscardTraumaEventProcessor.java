package xyz.zlatanov.frakkintoasters.event.trauma;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.discardExactly;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

public class DiscardTraumaEventProcessor extends EventProcessor<DiscardTraumaEvent> {

    /**
     * @return the decision to discard that many of his tokens, none when he holds none
     */
    public static Followup offer(GameView game, int playerNumber, int count) {
        val held = game.player(playerNumber).trauma().size();
        return held == 0 || count <= 0
                ? NONE
                : single(new PlayerDecisionEvent<>(playerNumber, DiscardTraumaEvent.class, discardExactly(count)));
    }

    @Override
    protected boolean isValid() {
        if (event.tokens() == null || event.tokens().isEmpty() || event.tokens().contains(DISASTER)) {
            return false;
        }
        val held = new ArrayList<>(player.trauma());
        if (!event.tokens().stream().allMatch(held::remove)) {
            return false;
        }
        return event.tokens().size() == Math.min(limit(), player.trauma().size());
    }

    private int limit() {
        if (event.discardLimit() == null) {
            return event.tokens().size();
        }
        return switch (event.discardLimit()) {
            case DISCARD_EXACTLY_1 -> 1;
            case DISCARD_EXACTLY_2 -> 2;
            case DISCARD_EXACTLY_3 -> 3;
            default -> throw new FrakCallTheAdmiralException("A trauma discard takes no " + event.discardLimit());
        };
    }

    @Override
    public Followup process() {
        ops.trauma().discard(player.number(), event.tokens());
        return NONE;
    }
}
