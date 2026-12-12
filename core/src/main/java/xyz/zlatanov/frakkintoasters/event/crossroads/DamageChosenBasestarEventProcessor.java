package xyz.zlatanov.frakkintoasters.event.crossroads;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBasestarEvent;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class DamageChosenBasestarEventProcessor extends EventProcessor<DamageChosenBasestarEvent> {

    @Override
    protected boolean isValid() {
        return galacticaBoard.shipsInSpace(BasestarView.class).stream().anyMatch(basestar -> basestar.id() == event.basestarId());
    }

    @Override
    public Followup process() {
        return single(new DamageBasestarEvent(event.basestarId()));
    }
}
