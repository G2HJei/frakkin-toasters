package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class EvacuateCivilianShipEventProcessor extends EventProcessor<EvacuateCivilianShipEvent> {

    public static boolean canEvacuate(GameView game) {
        val board = game.boards().newCaprica();
        return board.step() == NewCapricaStep.GALACTICA_IN_ORBIT && !board.preparedShips().isEmpty();
    }

    public static boolean canEvacuateTo(GameView game, Location area) {
        return canEvacuate(game) && VIPER_LAUNCH_SPACES.contains(area);
    }

    @Override
    protected boolean isValid() {
        return event.area() != null && canEvacuateTo(game, event.area());
    }

    @Override
    public Followup process() {
        ops.newCaprica().evacuateShip(event.area());
        return Followup.NONE;
    }
}
