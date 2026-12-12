package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class ReturnDestroyedViperEventProcessor extends EventProcessor<ReturnDestroyedViperEvent> {

    // The vipers are alike, so the lowest id comes back.
    @Override
    public Followup process() {
        game.removedComponents().items().stream()
                .filter(Viper.class::isInstance)
                .map(item -> ((Ship) item).id())
                .min(Integer::compare)
                .ifPresent(id -> ops.ship(id).repair());
        return NONE;
    }
}
