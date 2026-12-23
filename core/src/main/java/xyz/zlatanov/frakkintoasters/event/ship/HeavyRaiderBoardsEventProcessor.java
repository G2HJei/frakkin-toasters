package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.state.view.GalacticaBoardView.VIPER_LAUNCH_SPACES;

public class HeavyRaiderBoardsEventProcessor extends EventProcessor<HeavyRaiderBoardsEvent> {

    @Override
    protected boolean isValid() {
        return game.cylonShips().availableCenturions() > 0
                && galacticaBoard.shipsInSpace(HeavyRaider.class).stream()
                .anyMatch(heavyRaider -> heavyRaider.id() == event.heavyRaiderId()
                        && VIPER_LAUNCH_SPACES.contains(galacticaBoard.locate(heavyRaider)));
    }

    @Override
    public Followup process() {
        ops.ship(event.heavyRaiderId()).boardGalactica();
        return NONE;
    }
}
