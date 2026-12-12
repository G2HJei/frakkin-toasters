package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

public class ChooseAllyDrawerEventProcessor extends EventProcessor<ChooseAllyDrawerEvent> {

    @Override
    protected boolean isValid() {
        return player.number() == game.turn().currentPlayerNumber()
                && ReplaceAllyEventProcessor.mostTraumaCylons(game).contains(event.drawerNumber());
    }

    @Override
    public Followup process() {
        return Followup.single(new DrawAllyEvent(event.drawerNumber(), true));
    }
}
