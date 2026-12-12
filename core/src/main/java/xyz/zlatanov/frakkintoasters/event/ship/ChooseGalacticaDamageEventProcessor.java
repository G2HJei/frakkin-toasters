package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.RemoveAlliesEventProcessor;

import java.util.Set;

public class ChooseGalacticaDamageEventProcessor extends EventProcessor<ChooseGalacticaDamageEvent> {

    @Override
    protected boolean isValid() {
        return event.resolved() != null && event.returned() != null;
    }

    @Override
    public Followup process() {
        val damagedBefore = Set.copyOf(galacticaBoard.damagedLocations());
        ops.galactica().resolveDamage(event.resolved());
        ops.galactica().returnDamage(event.returned());
        return RemoveAlliesEventProcessor.afterDamage(game, damagedBefore, Followup.NONE);
    }
}
