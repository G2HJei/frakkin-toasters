package xyz.zlatanov.frakkintoasters.event.ship;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterBasestarOrCenturionDestroyed;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class DestroyBasestarEventProcessor extends EventProcessor<DestroyBasestarEvent> {

    // "Major Victory" and the other cards played after a basestar is destroyed
    static Followup destroy(GameOps ops, int basestarId) {
        ops.ship(basestarId).destroy();
        return single(new OpenInterruptWindowEvent(new AfterBasestarOrCenturionDestroyed()));
    }

    @Override
    public Followup process() {
        return galacticaBoard.shipsInSpace(BasestarView.class).stream().anyMatch(basestar -> basestar.id() == event.basestarId())
                ? destroy(ops, event.basestarId())
                : NONE;
    }
}
