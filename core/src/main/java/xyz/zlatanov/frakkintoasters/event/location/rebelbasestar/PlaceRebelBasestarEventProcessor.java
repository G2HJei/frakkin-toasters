package xyz.zlatanov.frakkintoasters.event.location.rebelbasestar;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class PlaceRebelBasestarEventProcessor extends EventProcessor<PlaceRebelBasestarEvent> {

    // Only the Earth objective has the Rebel Basestar (A3.6.3).
    public static boolean canPlace(GameView game) {
        return game.objective() == ObjectiveCard.EARTH;
    }

    @Override
    protected boolean isValid() {
        return event.allegiance() != null && canPlace(game);
    }

    @Override
    public Followup process() {
        ops.placeRebelBasestar(event.allegiance());
        return NONE;
    }
}
