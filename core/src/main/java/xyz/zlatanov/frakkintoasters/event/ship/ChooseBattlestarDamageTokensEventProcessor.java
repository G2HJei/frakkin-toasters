package xyz.zlatanov.frakkintoasters.event.ship;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.RemoveAlliesEventProcessor;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class ChooseBattlestarDamageTokensEventProcessor extends EventProcessor<ChooseBattlestarDamageTokensEvent> {

    @Override
    protected boolean isValid() {
        val lists = Stream.of(event.galacticaResolved(), event.pegasusResolved(), event.galacticaReturned(),
                event.pegasusReturned()).toList();
        return lists.stream().allMatch(Objects::nonNull)
                && lists.stream().flatMap(List::stream).allMatch(Objects::nonNull)
                && (event.pegasusResolved().isEmpty() || !pegasusBoard.destroyed());
    }

    @Override
    public Followup process() {
        val damagedBefore = Set.copyOf(galacticaBoard.damagedLocations());
        event.galacticaResolved().forEach(token -> ops.galactica().resolveDamage(token));
        event.pegasusResolved().forEach(token -> ops.pegasus().resolveDamage(token));
        event.galacticaReturned().forEach(token -> ops.galactica().returnDamage(token));
        event.pegasusReturned().forEach(token -> ops.pegasus().returnDamage(token));
        val wrecked = DestroyPegasusEventProcessor.isWrecked(game) ? single(new DestroyPegasusEvent()) : NONE;
        return RemoveAlliesEventProcessor.afterDamage(game, damagedBefore, wrecked);
    }
}
