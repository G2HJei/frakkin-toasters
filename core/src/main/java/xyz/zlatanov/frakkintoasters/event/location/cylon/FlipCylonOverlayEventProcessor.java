package xyz.zlatanov.frakkintoasters.event.location.cylon;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

public class FlipCylonOverlayEventProcessor extends EventProcessor<FlipCylonOverlayEvent> {

    // Only the Earth objective has the "Hub Destroyed" side, and it turns once.
    public static boolean canFlip(GameView game) {
        return game.objective() == ObjectiveCard.EARTH && !game.boards().galactica().hubDestroyed();
    }

    @Override
    protected boolean isValid() {
        return canFlip(game);
    }

    @Override
    public Followup process() {
        ops.galactica().flipCylonOverlay();
        return Followup.NONE;
    }
}
