package xyz.zlatanov.frakkintoasters.event.skillcheck.result;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RepairEventProcessor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

public class NeedsOfThePeoplePassEventProcessor extends EventProcessor<NeedsOfThePeoplePassEvent> {

    // Galactica's or Pegasus': the card names no ship. Asked only when one is damaged.
    public static boolean canRepair(GameView game) {
        return !game.boards().galactica().damagedLocations().isEmpty()
                || !game.boards().pegasus().destroyed() && !game.boards().pegasus().damagedLocations().isEmpty();
    }

    @Override
    protected boolean isValid() {
        return event.location() != null && RepairEventProcessor.isDamaged(game, event.location());
    }

    @Override
    public Followup process() {
        RepairEventProcessor.repairLocation(game, ops, event.location());
        return Followup.NONE;
    }
}
