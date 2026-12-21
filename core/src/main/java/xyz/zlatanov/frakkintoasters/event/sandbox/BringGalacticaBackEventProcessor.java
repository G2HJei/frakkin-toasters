package xyz.zlatanov.frakkintoasters.event.sandbox;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.newcaprica.GalacticaReturnsEvent;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class BringGalacticaBackEventProcessor extends EventProcessor<BringGalacticaBackEvent> {

    @Override
    protected boolean isValid() {
        return game.galacticaAway();
    }

    @Override
    public Followup process() {
        return single(new GalacticaReturnsEvent());
    }
}
