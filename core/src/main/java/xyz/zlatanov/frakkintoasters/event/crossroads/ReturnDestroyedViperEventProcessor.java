package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.ship.AlikeShips.BEST_VIPER_FIRST;

public class ReturnDestroyedViperEventProcessor extends EventProcessor<ReturnDestroyedViperEvent> {

    // Simplified as "Ragnar Anchorage" is: the best kind comes back, without asking which one.
    @Override
    public Followup process() {
        game.removedComponents().items().stream()
                .filter(HumanFighterView.class::isInstance)
                .map(Ship.class::cast)
                .min(BEST_VIPER_FIRST)
                .ifPresent(ship -> ops.ship(ship.id()).repair());
        return NONE;
    }
}
