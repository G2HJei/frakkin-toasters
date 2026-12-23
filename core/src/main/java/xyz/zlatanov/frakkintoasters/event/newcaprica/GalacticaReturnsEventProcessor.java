package xyz.zlatanov.frakkintoasters.event.newcaprica;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;

import static xyz.zlatanov.frakkintoasters.event.crossroads.PlaceBattleShipsEventProcessor.placeBattle;

public class GalacticaReturnsEventProcessor extends EventProcessor<GalacticaReturnsEvent> {

    @Override
    protected boolean isValid() {
        return game.galacticaAway();
    }

    // From here on the Cylon ship icons count again (rule 14.5.1), and what lay still in space comes back as it lies:
    // only galacticaAway() held it. The jump track isn't used any more (rule 8.7.2), so nothing resets it.
    @Override
    public Followup process() {
        ops.newCaprica().returnGalactica();
        return placeBattle(game, ops);
    }
}
