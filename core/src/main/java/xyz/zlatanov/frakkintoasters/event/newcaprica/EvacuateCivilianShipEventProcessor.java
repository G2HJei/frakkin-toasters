package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class EvacuateCivilianShipEventProcessor extends EventProcessor<EvacuateCivilianShipEvent> {

    public static boolean canEvacuate(GameView game) {
        return game.galacticaInOrbit() && !game.boards().newCaprica().preparedShips().isEmpty();
    }

    public static boolean canEvacuateTo(GameView game, Location area) {
        return canEvacuate(game) && VIPER_LAUNCH_SPACES.contains(area);
    }

    /**
     * @return an evacuation to each viper launch area, none when nothing can be evacuated
     */
    public static List<Event> evacuations(GameView game, int playerNumber) {
        return VIPER_LAUNCH_SPACES.stream()
                .filter(area -> canEvacuateTo(game, area))
                .<Event>map(area -> new EvacuateCivilianShipEvent(playerNumber, area))
                .toList();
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
