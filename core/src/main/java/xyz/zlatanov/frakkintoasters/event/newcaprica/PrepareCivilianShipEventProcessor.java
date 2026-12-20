package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

public class PrepareCivilianShipEventProcessor extends EventProcessor<PrepareCivilianShipEvent> {

    public static boolean canPrepare(GameView game) {
        return !game.boards().newCaprica().lockedShips().isEmpty();
    }

    @Override
    protected boolean isValid() {
        return canPrepare(game);
    }

    @Override
    public Followup process() {
        ops.newCaprica().prepareShip();
        return Followup.NONE;
    }
}
