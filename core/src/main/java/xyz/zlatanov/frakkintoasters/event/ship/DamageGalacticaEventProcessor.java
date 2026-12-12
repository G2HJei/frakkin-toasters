package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.RemoveAlliesEventProcessor;

import java.util.Set;

public class DamageGalacticaEventProcessor extends EventProcessor<DamageGalacticaEvent> {

    @Override
    public Followup process() {
        val damagedBefore = Set.copyOf(galacticaBoard.damagedLocations());
        ops.galactica().damage();
        return RemoveAlliesEventProcessor.afterDamage(game, damagedBefore, Followup.NONE);
    }
}
