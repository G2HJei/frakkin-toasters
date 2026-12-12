package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.RemoveAlliesEventProcessor;

import java.util.Objects;
import java.util.Set;

public class ChooseGalacticaDamageTokensEventProcessor extends EventProcessor<ChooseGalacticaDamageTokensEvent> {

    @Override
    protected boolean isValid() {
        return event.resolved() != null && event.returned() != null
                && event.resolved().stream().allMatch(Objects::nonNull)
                && event.returned().stream().allMatch(Objects::nonNull);
    }

    @Override
    public Followup process() {
        val damagedBefore = Set.copyOf(galacticaBoard.damagedLocations());
        event.resolved().forEach(token -> ops.galactica().resolveDamage(token));
        event.returned().forEach(token -> ops.galactica().returnDamage(token));
        return RemoveAlliesEventProcessor.afterDamage(game, damagedBefore, Followup.NONE);
    }
}
