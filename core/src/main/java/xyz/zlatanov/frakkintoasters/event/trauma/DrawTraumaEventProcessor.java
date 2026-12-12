package xyz.zlatanov.frakkintoasters.event.trauma;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.DISASTER;

public class DrawTraumaEventProcessor extends EventProcessor<DrawTraumaEvent> {

    /**
     * Trauma exists only under the Ionian Nebula, and only a player with a character draws it.
     */
    public static boolean hasTrauma(GameView game, int playerNumber) {
        return game.objective() == ObjectiveCard.IONIAN_NEBULA && game.player(playerNumber).character() != null;
    }

    @Override
    protected boolean isValid() {
        return event.count() > 0 && hasTrauma(game, player.number());
    }

    @Override
    public Followup process() {
        val trauma = ops.trauma();
        for (int drawn = 1; drawn <= event.count(); drawn++) {
            val token = trauma.draw(player.number());
            if (token.isEmpty()) {
                break; // an empty pool ends the draw
            }
            if (token.get() == DISASTER) {
                // shown at once, and resolved before the rest of the draw (rule 4.5.3)
                trauma.reveal(player.number(), DISASTER);
                return single(new TraumaDisasterEvent(player.number(), event.count() - drawn));
            }
        }
        trauma.returnDisasters(player.number());
        return NONE;
    }
}
